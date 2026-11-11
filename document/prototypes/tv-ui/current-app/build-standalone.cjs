// Package the same application and local artwork into one offline HTML file.
const fs = require('node:fs');
const path = require('node:path');
const read = name => fs.readFileSync(path.resolve(__dirname,name),'utf8');
const assets = {};
const files = [
    '../assets/series-cinema/key-visual.webp',
    '../assets/series-cinema/scene-1.jpg',
    '../assets/series-cinema/scene-3.jpg',
    '../previews/series-detail/episode-1.png',
    '../previews/series-detail/episode-2.png',
    '../previews/series-detail/poster.png'
];
for(const file of files){
    const mime={'.webp':'image/webp','.jpg':'image/jpeg','.png':'image/png'}[path.extname(file)];
    assets[file]='data:'+mime+';base64,'+fs.readFileSync(path.resolve(__dirname,file)).toString('base64');
}
const escape = value => value.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;');
const script = source => '<script>'+source.replace(/<\/script/gi,'<\\/script')+'</script>';
const loadAssets = `window.ReviewAssets=${JSON.stringify(assets)};
for(const key of Object.keys(window.ReviewAssets)){
    const [header,data]=window.ReviewAssets[key].split(',');
    const bytes=Uint8Array.from(atob(data),character=>character.charCodeAt(0));
    window.ReviewAssets[key]=URL.createObjectURL(new Blob([bytes],{type:header.slice(5,-7)}));
}`;
let html=read('index.html').replace(/\s*<link[^>]+rel="stylesheet"[^>]*>/g,'').replace(/\s*<script[^>]+src="[^"]+"[^>]*><\/script>/g,'');
html=html.replace('</head>',()=>'<style>'+read('../series-cinema-prototype.css')+'\n'+read('app.css')+'</style></head>');
html=html.replace('<a href="README.md" target="_blank">覆盖范围与验证说明</a>','<button id="standalone-help-button">覆盖范围与验证说明</button>');
const help='<dialog id="standalone-help" class="catalog"><button id="standalone-help-close" style="float:right;padding:8px 20px">关闭</button><pre style="white-space:pre-wrap;line-height:1.8;font-size:14px">'+escape(read('README.md'))+'</pre></dialog>';
const helpScript="document.getElementById('standalone-help-button').onclick=()=>document.getElementById('standalone-help').showModal();document.getElementById('standalone-help-close').onclick=()=>document.getElementById('standalone-help').close();";
html=html.replace('</body>',()=>help+script(loadAssets)+script(read('native-data.js'))+script(read('app.js'))+script(helpScript)+'</body>');
const output=path.join(__dirname,'dist/DDPlayTV.html');
fs.mkdirSync(path.dirname(output),{recursive:true});
fs.writeFileSync(output,html);
console.log('Standalone HTML: '+output+' ('+fs.statSync(output).size+' bytes)');
