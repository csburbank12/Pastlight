// Builds the Pastlight website into _site/ from the game (www/) and the pages in site/.
// Run: node scripts/build-site.mjs        (GitHub Actions runs it for you on every push)
// Needs only Node.js, no packages.
import { readFileSync, writeFileSync, mkdirSync, cpSync, rmSync, readdirSync, existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { createHash } from 'node:crypto';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const out = join(root, '_site');
const DESC = 'A one-thumb arcade game. Grab the light and dodge every path you have already taken. Play free in your browser.';

let game = readFileSync(join(root, 'www', 'index.html'), 'utf8');
const constant = name => {
  const m = new RegExp(`const ${name}=([^;\\n]*);`).exec(game);
  return m ? m[1].trim() : '';
};
const unquote = v => v.replace(/^['"]|['"]$/g, '');

const APP_ID = unquote(constant('APP_ID'));
const PLAY_LIVE = constant('PLAY_LIVE') === 'true';
const PKG = unquote(constant('PKG')) || 'com.chrisburbank.pastlight';
let SITE = unquote(constant('SITE')) || process.env.SITE_URL || '';
if (SITE && !SITE.endsWith('/')) SITE += '/';
// When the address is only known from the build (GitHub Pages), bake it into the web copy so shared links are exact.
if (SITE && constant('SITE') === "''") game = game.replace("const SITE='';", `const SITE='${SITE}';`);

const appStore = APP_ID ? `https://apps.apple.com/app/id${APP_ID}` : '';
const playStore = PLAY_LIVE ? `https://play.google.com/store/apps/details?id=${PKG}` : '';
const soon = appStore && playStore ? '' : appStore ? 'Coming soon to Android.' : playStore ? 'Coming soon to iPhone.' : 'Coming soon to iPhone and Android.';
const abs = p => (SITE ? SITE + p : p);

const esc = s => s.replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;');
const social = (title, desc, path) => [
  SITE ? `<link rel="canonical" href="${abs(path)}">` : '',
  `<meta property="og:type" content="website">`,
  `<meta property="og:site_name" content="Pastlight">`,
  `<meta property="og:title" content="${esc(title)}">`,
  `<meta property="og:description" content="${esc(desc)}">`,
  SITE ? `<meta property="og:url" content="${abs(path)}">` : '',
  `<meta property="og:image" content="${abs('img/og.jpg')}">`,
  `<meta property="og:image:width" content="1200">`,
  `<meta property="og:image:height" content="630">`,
  `<meta property="og:image:alt" content="Pastlight: a coral light with a trail of cyan afterimages">`,
  `<meta name="twitter:card" content="summary_large_image">`,
  APP_ID ? `<meta name="apple-itunes-app" content="app-id=${APP_ID}">` : '',
].filter(Boolean).join('\n');

// Keep or drop <!--NAME-->...<!--/NAME--> blocks.
const block = (s, name, keep) =>
  s.replace(new RegExp(`<!--${name}-->([\\s\\S]*?)<!--/${name}-->`, 'g'), (_, inner) => (keep ? inner : ''));

rmSync(out, { recursive: true, force: true });
cpSync(join(root, 'site'), out, { recursive: true });
mkdirSync(join(out, 'play', 'fonts'), { recursive: true });
cpSync(join(root, 'www', 'fonts'), join(out, 'play', 'fonts'), { recursive: true });

// Landing page and privacy page
for (const [file, path, title, desc] of [
  ['index.html', '', 'Pastlight: your past is the obstacle', DESC],
  ['privacy/index.html', 'privacy/', 'Pastlight privacy and support', 'Privacy policy and support for Pastlight on iPhone, Android and the web.'],
]) {
  let s = readFileSync(join(out, file), 'utf8');
  s = block(s, 'APPSTORE', !!appStore);
  s = block(s, 'PLAYSTORE', !!playStore);
  s = block(s, 'SOON', !!soon);
  s = s.replaceAll('{{APP_STORE_URL}}', appStore).replaceAll('{{PLAY_STORE_URL}}', playStore).replaceAll('{{SOON}}', soon);
  s = s.replace('<!--HEAD-->', social(title, desc, path));
  writeFileSync(join(out, file), s);
}

// The game, as an installable web app that also works offline
const gameHead = [
  `<meta name="description" content="${esc(DESC)}">`,
  '<meta name="theme-color" content="#120a0d">',
  '<link rel="manifest" href="manifest.webmanifest">',
  '<link rel="icon" href="../icons/favicon-32.png" sizes="32x32">',
  '<link rel="apple-touch-icon" href="../icons/apple-touch-icon.png">',
  '<meta name="mobile-web-app-capable" content="yes">',
  '<meta name="apple-mobile-web-app-capable" content="yes">',
  '<meta name="apple-mobile-web-app-status-bar-style" content="black-translucent">',
  '<meta name="apple-mobile-web-app-title" content="Pastlight">',
  social('Pastlight: beat my score', 'Same lights, same rules. Grab the light and dodge every path you have already taken.', 'play/'),
].join('\n');
if (!game.includes('</head>')) throw new Error('www/index.html has no </head>');
game = game.replace('</head>', gameHead + '\n</head>');
game = game.replace('</body>', `<script>if('serviceWorker' in navigator&&(location.protocol==='https:'||location.hostname==='localhost'||location.hostname==='127.0.0.1'))addEventListener('load',()=>navigator.serviceWorker.register('sw.js').catch(()=>{}))</script>\n</body>`);
writeFileSync(join(out, 'play', 'index.html'), game);

const fonts = readdirSync(join(out, 'play', 'fonts')).filter(f => f.endsWith('.woff2')).map(f => 'fonts/' + f);
const cached = ['index.html', 'manifest.webmanifest', ...fonts, '../icons/icon-192.png', '../icons/icon-512.png', '../icons/apple-touch-icon.png', '../icons/favicon-32.png'];
const hash = createHash('sha256');
for (const f of cached) hash.update(readFileSync(join(out, 'play', f)));
const version = 'pastlight-' + hash.digest('hex').slice(0, 12);
writeFileSync(join(out, 'play', 'sw.js'), `// Generated by scripts/build-site.mjs. Keeps the game playable offline.
const V='${version}';
const FILES=${JSON.stringify(cached)};
self.addEventListener('install',e=>{e.waitUntil(caches.open(V).then(c=>c.addAll(FILES)).then(()=>self.skipWaiting()))});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(n=>n.startsWith('pastlight-')&&n!==V).map(n=>caches.delete(n)))).then(()=>self.clients.claim()))});
self.addEventListener('fetch',e=>{
  const r=e.request;if(r.method!=='GET'||new URL(r.url).origin!==location.origin)return;
  if(r.mode==='navigate'){
    e.respondWith(fetch(r).then(res=>{if(res.ok){const cp=res.clone();caches.open(V).then(c=>c.put('index.html',cp))}return res}).catch(()=>caches.match('index.html')));
    return;
  }
  e.respondWith(caches.match(r).then(m=>m||fetch(r)));
});
`);

writeFileSync(join(out, '.nojekyll'), '');
if (!existsSync(join(out, 'img', 'og.jpg'))) throw new Error('site/img/og.jpg is missing');
console.log(`Built _site/ (${version})`);
console.log(`  Website address: ${SITE || '(not set; links use the page address)'}`);
console.log(`  App Store link: ${appStore || 'not live yet'} | Google Play link: ${playStore || 'not live yet'}`);
