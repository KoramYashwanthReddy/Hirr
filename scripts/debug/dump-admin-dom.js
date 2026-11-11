const { execSync } = require('child_process');
const chromePath = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
try {
    const html = execSync(`"${chromePath}" --headless=new --disable-gpu --dump-dom "file://${__dirname.replace(/\\/g, '/')}/frontend/app/admin/index.html"`, { timeout: 8000 }).toString();
    console.log('DUMP DOM LENGTH:', html.length);
    console.log('DUMP DOM TITLE:', html.match(/<title>.*<\/title>/)?.[0]);
} catch (e) {
    console.error('Error:', e.message);
}

