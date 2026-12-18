"""Verify the Jobs contract in a disposable PostgreSQL cluster, never the host DB."""
import argparse
import json
import os
from pathlib import Path
import re
import socket
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
RETIRED = """job_form_versions job_forms job_screening_criterion_items
job_screening_criteria job_syndication_publications job_risk_assessments
requisition_approval_stages company_requisition_workflow_templates
job_requisition_audits job_alert_deliveries bulk_job_row_results bulk_job_batches""".split()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--postgres-bin", type=Path, required=True)
    args = parser.parse_args()
    migration = ROOT / "src/main/resources/db/migration/V1_56__drop_consolidated_jobs_tables.sql"
    sql = migration.read_text(encoding="utf-8")
    code = re.sub(r"--[^\n]*", "", sql)
    assert re.findall(r"DROP\s+TABLE\s+IF\s+EXISTS\s+(\w+)", code, re.I) == RETIRED
    assert not re.search(r"\bCASCADE\b|DROP\s+COLUMN", code, re.I)
    created = set()
    for path in migration.parent.glob("*.sql"):
        created.update(re.findall(r"CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?(\w+)",
                                  path.read_text(encoding="utf-8-sig"), re.I))
    retained = sorted(name for name in created - set(RETIRED)
                      if name.startswith(("job_", "requisition_", "company_requisition_",
                                          "bulk_job_", "recruiter_response_")))
    assert len(retained) == 17, retained
    protected = retained + ["companies", "application_screening_item_assessments"]
    scratch = Path(tempfile.mkdtemp(prefix="jobs_v156_pg_", dir=ROOT / "target"))
    data = scratch / "data"
    env = {key: value for key, value in os.environ.items() if not key.upper().startswith("PG")}
    flags = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0

    def run(program, *arguments, check=True):
        suffix = ".exe" if os.name == "nt" else ""
        # pg_ctl can pass Windows pipe handles to the detached server. A real
        # output file avoids waiting for that server to close inherited pipes.
        with tempfile.TemporaryFile(mode="w+", encoding="utf-8") as output:
            result = subprocess.run([str(args.postgres_bin / (program + suffix)), *map(str, arguments)],
                                    cwd=ROOT, env=env, stdout=output, stderr=output,
                                    creationflags=flags, timeout=90)
            output.seek(0)
            result.stdout = output.read()
            result.stderr = result.stdout if result.returncode else ""
        with (scratch / "commands.log").open("a", encoding="utf-8") as log:
            log.write(result.stdout + result.stderr)
        if check and result.returncode:
            raise RuntimeError(f"{program} failed; inspect {scratch / 'commands.log'}")
        return result

    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        port = listener.getsockname()[1]
    assert port not in (5432, 5433)
    run("initdb", "-D", data, "-U", "jobs_contract", "--auth=trust", "--encoding=UTF8", "--locale=C")
    started = False
    try:
        run("pg_ctl", "-D", data, "-l", scratch / "server.log", "-o",
            f"-h 127.0.0.1 -p {port}", "-w", "start")
        started = True

        def execute(statement, check=True):
            return run("psql", "-X", "-h", "127.0.0.1", "-p", port, "-U", "jobs_contract",
                       "-d", "postgres", "-v", "ON_ERROR_STOP=1", "-At", "-c", statement, check=check)

        # Representative contract fixture: preserve sentinel rows/columns and
        # exercise the explicit retained-table FK plus child-table dependencies.
        fixture = "\n".join(f"CREATE TABLE {name} (id BIGINT PRIMARY KEY, sentinel TEXT NOT NULL);"
                            for name in protected + RETIRED)
        fixture += "\nALTER TABLE job_form_versions ADD form_id BIGINT REFERENCES job_forms(id);"
        fixture += "\nALTER TABLE job_screening_criterion_items ADD criteria_id BIGINT REFERENCES job_screening_criteria(id);"
        fixture += "\nALTER TABLE bulk_job_row_results ADD batch_id BIGINT REFERENCES bulk_job_batches(id);"
        fixture += "\nALTER TABLE application_screening_item_assessments ADD criterion_item_id BIGINT REFERENCES job_screening_criterion_items(id);"
        fixture += "\nALTER TABLE application_screening_item_assessments ADD criterion_snapshot JSONB DEFAULT '{\"id\":1}';"
        fixture += "\nALTER TABLE job_applications ADD form_version_id BIGINT REFERENCES job_form_versions(id);"
        for table, columns in {"job_postings": ["form_schema", "screening_config", "distribution_config", "metadata"],
                               "job_requisitions": ["approval_chain", "workflow_template"],
                               "companies": ["hiring_templates"], "job_applications": ["form_snapshot"]}.items():
            for column in columns:
                fixture += f"\nALTER TABLE {table} ADD {column} JSONB DEFAULT '{{}}';"
        fixture += "\n" + "\n".join(f"INSERT INTO {name}(id,sentinel) VALUES (1,'preserve');" for name in protected + RETIRED)
        fixture += "\nUPDATE application_screening_item_assessments SET criterion_item_id=1;"
        fixture += "\nUPDATE job_applications SET form_version_id=1;"
        quoted = ",".join(f"'{name}'" for name in protected)
        columns_query = ("SELECT table_name,column_name,data_type,is_nullable,column_default FROM information_schema.columns "
                         f"WHERE table_schema='public' AND table_name IN ({quoted}) ORDER BY table_name,ordinal_position")
        execute(fixture)
        before = execute(columns_query).stdout
        execute("BEGIN;\n" + sql + "\nCOMMIT;")
        assert execute(columns_query).stdout == before, "A retained column changed"
        for name in RETIRED:
            assert execute(f"SELECT to_regclass('{name}') IS NULL").stdout.strip() == "t", name
        for name in protected:
            assert execute(f"SELECT count(*) FROM {name} WHERE sentinel='preserve'").stdout.strip() == "1", name
        assert execute("SELECT criterion_item_id=1 AND criterion_snapshot->>'id'='1' FROM application_screening_item_assessments").stdout.strip() == "t"
        assert execute("SELECT form_version_id=1 FROM job_applications").stdout.strip() == "t"
        execute("BEGIN;\n" + sql + "\nCOMMIT;")  # optional tables / repeat safety

        execute("CREATE SCHEMA blocked; SET search_path=blocked;\n" + fixture +
                "\nCREATE TABLE unexpected_consumer (form_id BIGINT REFERENCES job_forms(id));")
        blocked = execute("BEGIN; SET search_path=blocked;\n" + sql + "\nCOMMIT;", check=False)
        assert blocked.returncode != 0 and "depend" in blocked.stderr.lower(), blocked.stderr
        assert execute("SELECT to_regclass('blocked.job_form_versions') IS NOT NULL").stdout.strip() == "t", "Failed drop did not roll back"
        report = {"migration": migration.name, "postgresContract": "PASS", "repeat": "PASS",
                  "unexpectedDependencyRollback": "PASS", "retiredCount": len(RETIRED),
                  "retainedCount": len(retained), "retainedTables": retained,
                  "retainedColumnsAndRowsUnchanged": True, "scratchDirectory": str(scratch),
                  "scopeNote": "17 includes job_applications and job_application_submission_ledger; application ownership is unchanged.",
                  "limitation": "Representative isolated contract fixture; not a full historical Flyway replay or production migration."}
        (ROOT / "target/jobs_v156_postgres_verification.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
        print(json.dumps(report, indent=2))
    finally:
        if started or (data / "postmaster.pid").exists():
            run("pg_ctl", "-D", data, "-m", "fast", "-w", "stop")


if __name__ == "__main__":
    main()
