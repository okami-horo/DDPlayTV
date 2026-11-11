// A loopback-only preview server. No app data, credentials or Android access.
const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
const types = {'.html':'text/html', '.css':'text/css', '.js':'text/javascript', '.json':'application/json', '.svg':'image/svg+xml', '.webp':'image/webp', '.png':'image/png', '.jpg':'image/jpeg', '.md':'text/plain'};
const port = Number(process.argv[2] || 4193);
const server = http.createServer((request, response) => {
    let pathname;
    try { pathname = decodeURIComponent(new URL(request.url, 'http://localhost').pathname); }
    catch { response.writeHead(400).end(); return; }
    if (pathname === '/') { response.writeHead(302, {Location:'/current-app/'}).end(); return; }
    if (pathname.endsWith('/')) pathname += 'index.html';
    const file = path.resolve(root, '.' + pathname);
    const relative = path.relative(root, file).replaceAll('\\', '/');
    const allowed = relative.startsWith('current-app/') || relative.startsWith('assets/') ||
        ['series-cinema-prototype.css', 'previews/series-detail/poster.png', 'previews/series-detail/episode-1.png', 'previews/series-detail/episode-2.png', 'previews/player-panel-layers/cinema-frame.jpg'].includes(relative);
    if (!allowed || !file.startsWith(root + path.sep) || !types[path.extname(file)] || !fs.existsSync(file) || !fs.statSync(file).isFile()) {
        response.writeHead(404).end('Not found'); return;
    }
    response.writeHead(200, {'Content-Type':types[path.extname(file)] + '; charset=utf-8', 'Cache-Control':'no-store', 'X-Content-Type-Options':'nosniff'});
    fs.createReadStream(file).pipe(response);
});
server.on('error', error => { console.error(error.message); process.exitCode = 1; });
server.listen(port, '127.0.0.1', () => console.log(`DDPlayTV UI review: http://127.0.0.1:${port}/`));
