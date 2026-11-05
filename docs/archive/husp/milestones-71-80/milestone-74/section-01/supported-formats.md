# Supported Export Formats — HUSP Module 74

## 1. Supported Formats Summary

| Format | Extension | Content-Type | Features & Security Countermeasures |
|---|---|---|---|
| **CSV** | `.csv` | `text/csv; charset=UTF-8` | RFC 4180 escaping, UTF-8 BOM (`0xEF, 0xBB, 0xBF`), Formula Injection neutralization (`=`, `+`, `-`, `@`, `\t`, `\r` escaped with single quote) |
| **XLSX** | `.xlsx` | `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` | Excel SpreadsheetML XML format with table styling, column autosizing, cell type tagging, formula disabling |
| **PDF** | `.pdf` | `application/pdf` | Pure Java PDF-1.4 binary generation, report title, generation timestamp, criteria summary, structured table, page counts, confidentiality notice |

---

## 2. Spreadsheet Formula Injection Defense (CSV & Excel)

Any cell value whose first character is `=`, `+`, `-`, `@`, `\t`, or `\r` is automatically neutralized by prefixing with a single quote (`'`). This prevents DDE (Dynamic Data Exchange) and external command execution vulnerabilities when exported spreadsheets are opened in spreadsheet tools like Microsoft Excel, LibreOffice Calc, or Google Sheets.

