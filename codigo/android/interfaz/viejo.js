// Si el WebView del teléfono es tan viejo que no entiende la app, se dice qué hacer en vez de dejar la pantalla vacía.
// Este archivo usa solo JavaScript de los de antes.
window.addEventListener('error', function (e) {
  if (!/SyntaxError/.test(e.message || '') || document.getElementById('viejo')) return;
  var d = document.createElement('div'), en = !/^es/.test(navigator.language || ''); d.id = 'viejo';
  d.style.cssText = 'position:fixed;top:0;right:0;bottom:0;left:0;z-index:999;padding:30vh 28px 0;background:#17102A;color:#fff;font:600 19px/1.4 system-ui;text-align:center';
  d.textContent = en ? 'Your phone needs a small update to open Skycloude. In the Play Store, search for "Android System WebView" and tap Update.' : 'Tu teléfono necesita una actualización chiquita para abrir Skycloude. En Play Store, busca «Android System WebView» y toca Actualizar.';
  document.body.appendChild(d);
});
