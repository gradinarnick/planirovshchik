// Сервис-воркер: установка сайта как приложения и работа без интернета
const C='plan-v17';
self.addEventListener('install',()=>self.skipWaiting());
self.addEventListener('activate',e=>e.waitUntil(clients.claim()));
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!=='GET'||u.origin!==location.origin)return;
e.respondWith(caches.open(C).then(async c=>{const hit=await c.match(e.request);
const net=fetch(e.request,{cache:'no-cache'}).then(async r=>{if(r&&r.ok){const old=hit?await hit.clone().text().catch(()=>null):null;c.put(e.request,r.clone());if(hit&&old!==null&&/\.(js|html)(\?|$)|\/$/.test(u.pathname+u.search)){const nw=await r.clone().text().catch(()=>null);if(nw!==null&&nw!==old)clients.matchAll().then(ws=>ws.forEach(w=>w.postMessage({updated:1})))}}return r}).catch(()=>hit);
if(hit){e.waitUntil(net.catch(()=>{}));return hit}return net}))});
self.addEventListener('notificationclick',e=>{e.notification.close();const id=e.notification.data&&e.notification.data.taskId;e.waitUntil(clients.matchAll({type:'window',includeUncontrolled:true}).then(ws=>{const w=ws.find(x=>x.url.startsWith(self.registration.scope));if(w){w.focus();if(id)w.postMessage({openTask:id});return}return clients.openWindow(self.registration.scope+(id?'#t='+id:''))}))});
