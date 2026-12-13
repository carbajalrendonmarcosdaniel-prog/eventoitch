/*
 * Calendario de la Agenda (sin librerías).
 * El selector de fecha del navegador no permite bloquear días, así que este calendario
 * muestra deshabilitados los sábados y domingos (salvo los días habilitados por el administrador),
 * las fechas pasadas y, en la fecha de fin, los días anteriores a la fecha de inicio.
 *
 * Uso en la vista: un <input type="hidden"> con la fecha real (yyyy-MM-dd) que se envía al servidor
 * y un <input type="text" readonly> que se muestra al usuario (dd/mm/aaaa).
 *   crearCalendario({ oculto: 'fechaInicio', visible: 'fechaInicioTexto', habilitados: [...], minimo: 'yyyy-MM-dd' })
 */
var MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio',
             'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];

function aTexto(f) {
    var m = String(f.getMonth() + 1).padStart(2, '0');
    var d = String(f.getDate()).padStart(2, '0');
    return f.getFullYear() + '-' + m + '-' + d;
}

function deTexto(t) {
    if (!t) return null;
    var p = t.split('-');
    return new Date(Number(p[0]), Number(p[1]) - 1, Number(p[2]));
}

function crearCalendario(cfg) {
    var oculto = document.getElementById(cfg.oculto);
    var visible = document.getElementById(cfg.visible);
    var habilitados = cfg.habilitados || [];

    var caja = document.createElement('div');
    caja.className = 'calendario';
    caja.hidden = true;
    visible.parentNode.style.position = 'relative';
    visible.parentNode.appendChild(caja);

    var seleccion = deTexto(oculto.value);
    var mes = seleccion ? new Date(seleccion) : new Date();
    mes.setDate(1);

    function mostrarTexto() {
        var f = deTexto(oculto.value);
        visible.value = f ? String(f.getDate()).padStart(2, '0') + '/' + String(f.getMonth() + 1).padStart(2, '0') + '/' + f.getFullYear() : '';
    }

    // ¿Se puede elegir ese día?
    function permitido(f) {
        var t = aTexto(f);
        var minimo = typeof cfg.minimo === 'function' ? cfg.minimo() : cfg.minimo;
        if (minimo && t < minimo) return false;               // fecha pasada o antes del inicio
        var dia = f.getDay();                                  // 0 = domingo, 6 = sábado
        if ((dia === 0 || dia === 6) && habilitados.indexOf(t) === -1) return false;
        return true;
    }

    function dibujar() {
        caja.innerHTML = '';
        var cab = document.createElement('div');
        cab.className = 'cal-cabecera';
        var ant = document.createElement('button');
        ant.type = 'button'; ant.innerHTML = '&#8249;'; ant.title = 'Mes anterior';
        ant.onclick = function () { mes.setMonth(mes.getMonth() - 1); dibujar(); };
        var sig = document.createElement('button');
        sig.type = 'button'; sig.innerHTML = '&#8250;'; sig.title = 'Mes siguiente';
        sig.onclick = function () { mes.setMonth(mes.getMonth() + 1); dibujar(); };
        var titulo = document.createElement('span');
        titulo.textContent = MESES[mes.getMonth()] + ' de ' + mes.getFullYear();
        cab.appendChild(ant); cab.appendChild(titulo); cab.appendChild(sig);
        caja.appendChild(cab);

        var tabla = document.createElement('div');
        tabla.className = 'cal-dias';
        ['do', 'lu', 'ma', 'mi', 'ju', 'vi', 'sá'].forEach(function (n) {
            var e = document.createElement('span');
            e.className = 'cal-nombre';
            e.textContent = n;
            tabla.appendChild(e);
        });
        for (var i = 0; i < mes.getDay(); i++) {
            tabla.appendChild(document.createElement('span'));
        }
        var hoy = aTexto(new Date());
        var total = new Date(mes.getFullYear(), mes.getMonth() + 1, 0).getDate();
        for (var d = 1; d <= total; d++) {
            var f = new Date(mes.getFullYear(), mes.getMonth(), d);
            var t = aTexto(f);
            var b = document.createElement('button');
            b.type = 'button';
            b.textContent = d;
            if (t === hoy) b.classList.add('cal-hoy');
            if (t === oculto.value) b.classList.add('cal-elegido');
            if ((f.getDay() === 0 || f.getDay() === 6) && habilitados.indexOf(t) !== -1) {
                b.classList.add('cal-habilitado');
                b.title = 'Día habilitado por el administrador';
            }
            if (permitido(f)) {
                b.onclick = (function (valor) {
                    return function () {
                        oculto.value = valor;
                        mostrarTexto();
                        caja.hidden = true;
                        if (cfg.alCambiar) cfg.alCambiar(valor);
                    };
                })(t);
            } else {
                b.disabled = true;
                b.title = (f.getDay() === 0 || f.getDay() === 6) ? 'Fin de semana (no habilitado)' : 'No disponible';
            }
            tabla.appendChild(b);
        }
        caja.appendChild(tabla);

        var pie = document.createElement('div');
        pie.className = 'cal-pie';
        pie.innerHTML = '<span class="cal-muestra"></span> fin de semana habilitado';
        caja.appendChild(pie);
    }

    visible.addEventListener('click', function () {
        var f = deTexto(oculto.value);
        if (f) { mes = new Date(f); mes.setDate(1); }
        dibujar();
        caja.hidden = !caja.hidden;
    });
    document.addEventListener('click', function (e) {
        if (!caja.contains(e.target) && e.target !== visible) caja.hidden = true;
    });

    mostrarTexto();
    return {
        // Borra la fecha si ya no es válida (por ejemplo, la fecha de fin quedó antes del inicio)
        revisar: function () {
            var f = deTexto(oculto.value);
            if (f && !permitido(f)) { oculto.value = ''; mostrarTexto(); }
        }
    };
}
