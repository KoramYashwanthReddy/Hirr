import fs from 'fs';
import path from 'path';

function convertSql(sql) {
    let result = '';
    let i = 0;
    const len = sql.length;
    let inSingleQuote = false;
    let inLineComment = false;
    let inBlockComment = false;
    let dollarTag = null;

    while (i < len) {
        if (inLineComment) {
            result += sql[i];
            if (sql[i] === '\n') inLineComment = false;
            i++;
            continue;
        }
        if (inBlockComment) {
            result += sql[i];
            if (sql[i] === '*' && sql[i + 1] === '/') {
                result += '/';
                inBlockComment = false;
                i += 2;
                continue;
            }
            i++;
            continue;
        }
        if (dollarTag !== null) {
            if (sql.startsWith(dollarTag, i)) {
                result += dollarTag;
                i += dollarTag.length;
                dollarTag = null;
                continue;
            }
            result += sql[i++];
            continue;
        }
        if (inSingleQuote) {
            result += sql[i];
            if (sql[i] === "'") {
                if (sql[i + 1] === "'") {
                    result += "'";
                    i += 2;
                    continue;
                } else {
                    inSingleQuote = false;
                }
            }
            i++;
            continue;
        }

        // Check comment starts
        if (sql[i] === '-' && sql[i + 1] === '-') {
            inLineComment = true;
            result += '--';
            i += 2;
            continue;
        }
        if (sql[i] === '/' && sql[i + 1] === '*') {
            inBlockComment = true;
            result += '/*';
            i += 2;
            continue;
        }
        // Check single quote
        if (sql[i] === "'") {
            inSingleQuote = true;
            result += "'";
            i++;
            continue;
        }
        // Check dollar quote start
        if (sql[i] === '$') {
            const m = sql.slice(i).match(/^(\$[a-zA-Z0-9_]*\$)/);
            if (m) {
                dollarTag = m[1];
                result += dollarTag;
                i += dollarTag.length;
                continue;
            }
        }
        // Check semicolon
        if (sql[i] === ';') {
            result += '^^^';
            i++;
            continue;
        }

        result += sql[i++];
    }
    return result;
}

const manualDir = path.resolve('src/main/resources/db/manual');
const schemaFile = path.resolve('src/main/resources/schema.sql');

// Read existing schema.sql
const existingSchema = fs.readFileSync(schemaFile, 'utf8');

// Find all files starting from V165 up to V196
const files = fs.readdirSync(manualDir)
    .filter(f => /^V1(6[5-9]|[7-9][0-9])_.*\.sql$/.test(f))
    .sort((a, b) => {
        const numA = parseInt(a.match(/^V(\d+)/)[1], 10);
        const numB = parseInt(b.match(/^V(\d+)/)[1], 10);
        return numA - numB;
    });

console.log(`Found ${files.length} migration files to append from V165 to V196.`);

let appendedContent = '';

for (const file of files) {
    const filePath = path.join(manualDir, file);
    const content = fs.readFileSync(filePath, 'utf8');
    const converted = convertSql(content);

    appendedContent += `\n\n\n-- Source: ${file}\n`;
    appendedContent += converted.trim() + '\n';
    console.log(`Processed: ${file}`);
}

fs.writeFileSync(schemaFile, existingSchema.trim() + appendedContent);
console.log(`Successfully updated ${schemaFile}`);

