// Acomoda el cielo a una ventana ancha: el avión vive en la columna izquierda.
window.CIELO = { z: (w) => w > 860 ? 1.3 : 1, cx: W => innerWidth > 860 ? W * .27 : W * .5, ax: W => innerWidth > 860 ? W * .33 : W * .58, luna: W => innerWidth > 860 ? W * .48 : W * .82, lim: () => 150 };
