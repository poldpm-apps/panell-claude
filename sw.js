// Service worker de XatiClaut. No guarda res a la memòria cau, excepte el que comparteixes:
// «Compartir → XatiClaut» envia aquí el text, l'enllaç o la imatge, i la pàgina ho recull i ho puja al Drive.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url);
  if (u.origin !== location.origin) return;
  if (e.request.method === 'POST' && u.pathname.endsWith('/comparteix')) {
    e.respondWith(rebCompartit(e.request));
    return;
  }
  if (e.request.method !== 'GET') return;
  e.respondWith(fetch(e.request));
});
async function rebCompartit(req){
  const desti = new URL('./?comparteix=1', self.registration.scope).href;
  try {
    const f = await req.formData();
    const c = await caches.open('xc-comparteix');
    const kd = new URL('compartit-dades', self.registration.scope).href;
    const kf = new URL('compartit-fitxer', self.registration.scope).href;
    const dades = {titol: String(f.get('titol') || ''), text: String(f.get('text') || ''), enllac: String(f.get('enllac') || ''), quan: Date.now()};
    const fitxer = f.getAll('fitxer').find(x => x && x.size);
    if (fitxer) {
      await c.put(kf, new Response(fitxer, {headers: {'content-type': fitxer.type || 'application/octet-stream'}}));
      dades.fitxer = {nom: fitxer.name || 'captura', mime: fitxer.type || ''};
    } else {
      await c.delete(kf);
    }
    await c.put(kd, new Response(JSON.stringify(dades), {headers: {'content-type': 'application/json'}}));
  } catch (err) {}
  return Response.redirect(desti, 303);
}
