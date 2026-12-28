// Convierte una orden en la dirección que abre la app correcta. Sin internet y sin IA.
const NORMA = s => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/\s+/g, ' ').trim();

// ---------- cuentas: «15% de 340», «25 por 4», «raíz cuadrada de 81». Se leen con un analizador; nunca se ejecuta texto.
const resuelve = texto => {
  const CAMBIA = [[/^(?:cuanto (?:es|son|da|sale|vale)|calcula|calculame|resuelve|a cuanto equivale)(?: el| la)? /, ''], [/(\d) ?(?:por ?ciento|%) de(?:l)? /g, '$1%*'], [/mitad de |la mitad de /g, '0.5*'], [/(?:el )?doble de /g, '2*'], [/(?:el )?triple de /g, '3*'], [/raiz (?:cuadrada )?de /g, '√'], [/ al cuadrado/g, '^2'], [/ al cubo/g, '^3'], [/ elevado al? (?:la )?/g, '^'], [/ dividido (?:entre |por )?| entre /g, '/'], [/ por ciento/g, '%'], [/ multiplicado por | por /g, '*'], [/ mas /g, '+'], [/ menos /g, '-'], [/[×·]/g, '*'], [/÷/g, '/'], [/−/g, '-'], [/\$/g, '']];
  if (/^\d+(?:-\d+){2,}$|^\d+(?:\/\d+){2,}$/.test(texto)) return null; // un teléfono o una fecha
  let s = texto; for (const [a, b] of CAMBIA) s = s.replace(a, b);
  while (/(\d),(\d{3})(?!\d)/.test(s)) s = s.replace(/(\d),(\d{3})(?!\d)/g, '$1$2'); // 1,200,000: aquí la coma separa miles
  s = s.replace(/(\d),(\d)/g, '$1.$2').replace(/([\d)%]) ?x ?(?=[\d(])/g, '$1*');
  if (s.length > 200 || !/^[\d.+*/^()%√ -]+$/.test(s) || !/[\d)%] *[+*/^-] *[\d(√-]|√|%/.test(s)) return null;
  s = s.replace(/ /g, ''); let i = 0, hondo = 0, solo = false; const RARA = {}, baja = f => { if (++hondo > 40) throw RARA; const v = f(); hondo--; return v; };
  const signo = () => {
    solo = false; const c = s[i]; let v;
    if (c === '-' || c === '+') { i++; v = baja(potencia); return c === '-' ? -v : v; }
    if (c === '√') { i++; v = baja(signo); if (v < 0) throw 'Un número negativo no tiene raíz cuadrada real.'; return Math.sqrt(v); }
    if (c === '(') { i++; v = baja(suma); if (s[i++] !== ')') throw RARA; } else { const m = /^(?:\d+\.?\d*|\.\d+)(?![\d.])/.exec(s.slice(i)); if (!m) throw RARA; i += m[0].length; v = +m[0]; }
    solo = false; if (s[i] === '%') { i++; v /= 100; solo = true; } return v;
  };
  const potencia = () => { const a = signo(); if (s[i] !== '^') return a; i++; const b = baja(potencia); solo = false; return a ** b; };
  const producto = () => { let a = potencia(); while (s[i] === '*' || s[i] === '/') { const d = s[i++] === '/', b = potencia(); solo = false; if (d && !b) throw 'No se puede dividir entre cero.'; a = d ? a / b : a * b; } return a; };
  const suma = () => { let a = producto(); while (s[i] === '+' || s[i] === '-') { const r = s[i++] === '-'; let b = producto(); if (solo) b *= a; a = r ? a - b : a + b; solo = false; } return a; }; // 340 + 15% es 340 más el 15% de 340
  try { const v = suma(); if (i < s.length) return null; if (!isFinite(v)) return { t: 'Ese resultado no lo puedo escribir.', mal: true }; return { t: `Da ${numero(v)}.` }; } catch (e) { if (e === RARA) return null; if (typeof e === 'string') return { t: e, mal: true }; throw e; }
};
const numero = v => { const a = Math.abs(v); if (!v) return '0'; if (a >= 1e15 || a < 1e-9) return String(+v.toPrecision(10)); return new Intl.NumberFormat('en-US', { maximumFractionDigits: Math.max(0, Math.min(10, 14 - Math.floor(Math.log10(a)))) }).format(v); };

const entiende = (texto, o = {}) => {
  const q = encodeURIComponent, limpio = texto.trim().replace(/[.!?¡¿]+$/g, '').replace(/^[¡¿\s]+/, '').replace(/^(?:(?:oye|hey|hola|ok|por favor|porfa),?\s+)?(?:sky ?cloude?|sky ?claude|sky)[,:]?\s+/i, '').replace(/^(?:por favor|porfa|oye|puedes|quiero que)[,]?\s+/i, '').replace(/,?\s+(?:por favor|porfa|gracias)$/i, ''), n = NORMA(limpio);
  // busca en el texto sin acentos, pero devuelve lo que se escribió tal cual
  const m = re => { const r = new RegExp('^(?:' + re + ')$', 'd').exec(n); return r && (i => r.indices[i] ? (n.length === limpio.length ? limpio : n).slice(...r.indices[i]).trim() : ''); };
  const SITIO = { youtube: ['YouTube', x => 'https://www.youtube.com/results?search_query=' + q(x), 'https://www.youtube.com/'], google: ['Google', x => 'https://www.google.com/search?q=' + q(x), 'https://www.google.com/'], imagenes: ['Imágenes', x => 'https://www.google.com/search?tbm=isch&q=' + q(x), 'https://images.google.com/'], spotify: ['Spotify', x => 'https://open.spotify.com/search/' + q(x), 'https://open.spotify.com/'], tiktok: ['TikTok', x => 'https://www.tiktok.com/search?q=' + q(x), 'https://www.tiktok.com/'], mapas: ['Mapas', x => 'https://maps.apple.com/?q=' + q(x), 'https://maps.apple.com/'], maps: ['Google Maps', x => 'https://www.google.com/maps/search/?api=1&query=' + q(x), 'https://www.google.com/maps'], amazon: ['Amazon', x => `https://www.amazon.com${o.en ? '' : '.mx'}/s?k=` + q(x), `https://www.amazon.com${o.en ? '' : '.mx'}/`], wikipedia: ['Wikipedia', x => `https://${o.en ? 'en' : 'es'}.wikipedia.org/w/index.php?search=` + q(x), `https://${o.en ? 'en' : 'es'}.wikipedia.org/`], twitch: ['Twitch', x => 'https://www.twitch.tv/search?term=' + q(x), 'https://www.twitch.tv/'], netflix: ['Netflix', x => 'https://www.netflix.com/search?q=' + q(x), 'https://www.netflix.com/'], roblox: ['Roblox', x => 'https://www.roblox.com/discover/?Keyword=' + q(x), 'https://www.roblox.com/'], instagram: ['Instagram', null, 'https://www.instagram.com/'], facebook: ['Facebook', null, 'https://www.facebook.com/'], whatsapp: ['WhatsApp', null, 'https://wa.me/'], x: ['X', x => 'https://x.com/search?q=' + q(x), 'https://x.com/'], twitter: ['X', x => 'https://x.com/search?q=' + q(x), 'https://x.com/'], discord: ['Discord', null, 'https://discord.com/app'], gmail: ['Gmail', null, 'https://mail.google.com/'], claude: ['Claude', null, 'https://claude.ai/'], chatgpt: ['ChatGPT', null, 'https://chatgpt.com/'], mensajes: ['Mensajes', null, 'sms:'], telefono: ['Teléfono', null, 'tel:'], facetime: ['FaceTime', null, 'facetime:'], correo: ['Correo', null, 'mailto:'], atajos: ['Atajos', null, 'shortcuts://'], calendario: ['Calendario', null, 'calshow://'], musica: ['Música', null, 'https://music.apple.com/'], 'app store': ['App Store', null, 'https://apps.apple.com/'] };
  const CON = Object.keys(SITIO).filter(k => SITIO[k][1]).sort((a, b) => b.length - a.length).join('|'), TODOS = Object.keys(SITIO).sort((a, b) => b.length - a.length).join('|'), abre = (s, x) => { const [nom, busca, casa] = SITIO[NORMA(s)]; return x ? { u: busca(x), t: `Buscando «${x}» en ${nom}` } : { u: casa, t: 'Abriendo ' + nom }; };
  let r; if (!n) return null;
  if (r = resuelve(n)) return r;
  if (m('(?:(?:pon|ponme|crea|inicia|haz|activa|dame) )?(?:un |una |el |otro )?(?:temporizador|timer|cuenta regresiva)(?: .*)?|(?:avisame|recuerdame) (?:.* )?(?:en|dentro de) (?:\\d+|un|una|media|dos|tres|cinco|diez|quince|veinte|treinta) ?(?:segundo|minuto|hora|min|h)s?.*|cancela el temporizador|cuanto falta')) return { falta: 'temporizador' };
  if (m('que (?:dia|fecha) es(?: hoy)?|dime la fecha')) return { t: `Hoy es ${new Date().toLocaleDateString(o.en ? 'en-US' : 'es-MX', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}.` };
  if (m('(?:lanza|tira) una moneda|cara o cruz|aguila o sol')) return { t: Math.random() < .5 ? 'Cayó cara.' : 'Cayó cruz.' };
  if (m('(?:lanza|tira) (?:un|el) dado')) return { t: `Salió el ${1 + Math.floor(Math.random() * 6)}.` };
  if (r = m('(?:llama|llamale|marca|marcale)(?: por telefono)? (?:al? )?(?:numero )?(\\+?[\\d\\s().-]{3,20})')) return { u: 'tel:' + r(1).replace(/[^\d+]/g, ''), t: 'Llamando a ' + r(1) };
  if (m('(?:llama|llamale|marca|marcale) .+')) return { falta: 'contacto' };
  if (r = m('(?:manda|mandame|envia|escribe|haz)(?:le)?(?: un| el)?(?: mensaje(?: de| por)?)? (?:whatsapp|wasap|guasap|whats)(?: que diga| diciendo| con)?:? (.+)')) return { u: 'https://wa.me/?text=' + q(r(1)), t: 'WhatsApp listo: elige a quién' };
  if (r = m('(?:manda|envia|escribe|haz)(?:le)?(?: un)? (?:mensaje|sms)(?: que diga| diciendo| con)?:? (.+)')) return { u: 'sms:&body=' + q(r(1)), t: 'Mensaje listo: elige a quién' };
  if (r = m('(?:manda|envia|escribe|haz)(?:le)?(?: un)? (?:correo|email|mail)(?: a ([^\\s@]+@[^\\s@]+))?(?: que diga| diciendo| con)?:? ?(.*)')) return { u: 'mailto:' + (r(1) || '') + (r(2) ? '?body=' + q(r(2)) : ''), t: 'Correo listo' };
  if (r = m('(?:llevame|llevanos|como llego|como llegar|ruta|direcciones|navega) (?:al? |hacia |hasta |para )?(.+)')) return { u: 'https://maps.apple.com/?daddr=' + q(r(1)), t: 'Ruta a ' + r(1) };
  if (r = m('(?:donde (?:esta|queda|hay)|busca(?:me)? (?:un|una) (.+?) cerca|(.+) cerca de (?:mi|aqui))(?: (.+))?')) { const x = r(1) || r(2) || r(3); if (x) return { u: 'https://maps.apple.com/?q=' + q(x), t: 'Mapas: ' + x }; }
  if (m('(?:prende|enciende|apaga|cambia|pon)(?: la)? (?:linterna|lampara|luz)')) return o.atajos ? { u: 'shortcuts://run-shortcut?name=' + q(o.en ? 'Skycloude flashlight' : 'Skycloude linterna'), t: 'Linterna' } : { falta: 'linterna' };
  if (m('(?:pon|ponme|crea|haz)(?: una| la)? alarma(?: .*)?|despiertame .*')) return o.atajos ? { u: 'shortcuts://run-shortcut?name=' + q(o.en ? 'Skycloude alarm' : 'Skycloude alarma') + '&input=text&text=' + q(o.en ? o.tal : limpio), t: 'Alarma' } : { falta: 'alarma' };
  if (r = m(`(?:abre|abreme|ve a|entra a) (?:el |la |mi )?(${CON}) (?:y )?(?:busca(?:me)?|pon(?:me)?|reproduce) (.+)`)) return abre(r(1), r(2));
  if (r = m(`(?:busca(?:me)?|googlea|encuentra) en (${CON}) (.+)`)) return abre(r(1), r(2));
  if (r = m(`(?:busca(?:me)?|encuentra|pon(?:me)?|reproduce)(?: la cancion| musica de| videos? de| un video de)? (.+) en (${CON})`)) return abre(r(2), r(1));
  if (r = m('(?:pon(?:me)?|reproduce|toca)(?: la cancion| musica de| videos? de| un video de)? (.+)')) return abre('youtube', r(1));
  if (r = m('(?:busca(?:me)?|googlea|encuentra) (.+)')) return abre('google', r(1));
  if (r = m(`(?:abre|abreme|ve a|entra a|muestrame)(?: el| la| los| las| mi| mis)?(?: app(?: de)?)? (${TODOS})`)) return abre(r(1));
  if (r = m('(?:abre|abreme|ve a|entra a) ([\\w-]+(?:\\.[\\w-]+)+(?:/\\S*)?)')) return { u: 'https://' + r(1), t: 'Abriendo ' + r(1) };
  if (m('(?:hola|buenas|que tal|que onda|hey)')) return { t: '¿A dónde volamos?' };
  if (m('(?:que hora es|dime la hora)')) return { t: 'Son las ' + new Date().toLocaleTimeString(o.en ? 'en-US' : 'es-MX', { hour: 'numeric', minute: '2-digit' }) };
  return { u: o.ia === 'chatgpt' ? 'https://chatgpt.com/?q=' + q(o.tal || limpio) : 'https://claude.ai/new?q=' + q(o.tal || limpio), t: `Se lo paso a ${o.ia === 'chatgpt' ? 'ChatGPT' : 'Claude'}`, ia: true };
};
if (typeof module !== 'undefined') module.exports = { entiende, resuelve };
