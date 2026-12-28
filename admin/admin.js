// El panel de admin, abierto desde cualquier navegador. La llave solo vive mientras esta pestaña siga abierta.
// Creado por JOSHUARAY432 (@djjshf46)
Tema.acento(8); Tema.estela = 'galaxia'; Cielo.pon({ activo: true, ocupado: false, paso: false, cfg: { color: 8, avion: true, planea: false } });
$('aire').onclick = e => { if (Cielo.sobre(e.clientX, e.clientY)) { Cielo.gira(); son('vuela'); } };
RedWeb('hay').then(({ hay }) => { Vivo.arranca({ red: RedWeb, so: 'web', chip: $('aire'), solo: true, esAdmin: hay, espera: 200, admin: () => Admin.abre() }); $('abre').onclick = () => Admin.abre(); Admin.abre(); });
