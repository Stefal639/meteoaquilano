/*
 * Mappa delle stazioni e delle webcam dell'app Meteo AQuilano.
 * I dati arrivano dall'app tramite maMap.setData(...); i tocchi su
 * "Apri stazione" e sulle immagini vengono passati all'app con window.MAMap.
 */
(function () {
  'use strict';

  // Scala colori della temperatura: blu scuro a -30 °C, rosso scuro a +40 °C.
  var STOPS = [
    [-30, [10, 31, 92]],    // blu scuro
    [-20, [29, 63, 158]],
    [-10, [47, 111, 209]],
    [-5,  [75, 155, 224]],
    [0,   [143, 208, 242]], // azzurro
    [5,   [127, 212, 168]],
    [10,  [199, 227, 106]], // verde-giallo
    [15,  [244, 221, 76]],  // giallo
    [20,  [246, 170, 58]],  // arancio
    [25,  [239, 116, 48]],
    [30,  [214, 58, 42]],   // rosso
    [35,  [165, 29, 34]],
    [40,  [94, 11, 18]]     // rosso scuro
  ];

  function tempColor(t) {
    if (t <= STOPS[0][0]) return STOPS[0][1];
    var last = STOPS[STOPS.length - 1];
    if (t >= last[0]) return last[1];
    for (var i = 1; i < STOPS.length; i++) {
      if (t <= STOPS[i][0]) {
        var a = STOPS[i - 1], b = STOPS[i];
        var k = (t - a[0]) / (b[0] - a[0]);
        return [0, 1, 2].map(function (c) { return Math.round(a[1][c] + (b[1][c] - a[1][c]) * k); });
      }
    }
    return last[1];
  }

  function rgb(c) { return 'rgb(' + c.join(',') + ')'; }

  // Testo bianco sui colori scuri, scuro sui colori chiari.
  function textColor(c) {
    var lum = (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255;
    return lum > 0.6 ? '#10231b' : '#ffffff';
  }

  function fmt1(v) { return v == null ? '—' : v.toFixed(1).replace('.', ',') + '°'; }
  function ballText(v) { return v == null ? '—' : Math.round(v) + '°'; }

  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (ch) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch];
    });
  }

  var bridge = window.MAMap;

  // ----------------------------------------------------------------- Mappa
  var map = L.map('map', { zoomControl: false, attributionControl: true })
    .setView([42.30, 13.50], 9);
  L.control.zoom({ position: 'topright' }).addTo(map);
  L.tileLayer(
    'https://sgx.geodatenzentrum.de/wmts_topplus_open/tile/1.0.0/web_grau/default/WEBMERCATOR/{z}/{y}/{x}.png',
    { maxZoom: 16, attribution: 'Mappa &copy; <a href="https://gdz.bkg.bund.de">BKG</a> (TopPlusOpen)' }
  ).addTo(map);

  // Palline più grandi quando si ingrandisce
  function updateZoomClass() {
    var z = map.getZoom();
    var el = map.getContainer();
    el.classList.toggle('zoom-mid', z >= 10 && z < 12);
    el.classList.toggle('zoom-high', z >= 12);
  }
  map.on('zoomend', updateZoomClass);
  updateZoomClass();

  var stationLayer = L.layerGroup();
  var webcamLayer = L.layerGroup();
  var currentLayer = 'stations';
  var fitted = { stations: false, webcams: false };
  var data = { stations: [], webcams: [] };

  // Legenda: stesso gradiente usato per le palline
  (function buildLegend() {
    var parts = [];
    for (var t = -30; t <= 40; t += 5) {
      parts.push(rgb(tempColor(t)) + ' ' + ((t + 30) / 70 * 100).toFixed(1) + '%');
    }
    document.querySelector('.legend-bar').style.background = 'linear-gradient(to right,' + parts.join(',') + ')';
  })();

  function stationPopup(s) {
    var sub = [s.alt != null ? s.alt + ' m' : null, s.updated ? 'agg. ' + s.updated : null]
      .filter(Boolean).join(' · ');
    var status = s.status === 'offline' ? ' (offline)' : (s.status === 'disconnected' ? ' (dati non aggiornati)' : '');
    return '<div class="p-name">' + esc(s.name) + '</div>' +
      '<div class="p-sub">' + esc(sub + status) + '</div>' +
      '<div class="p-temp">' + (s.status === 'offline' ? '—' : esc(fmt1(s.temp))) + '</div>' +
      '<div class="p-row">' +
        '<span class="p-min">↓ ' + esc(fmt1(s.min)) + '</span>' +
        '<span class="p-max">↑ ' + esc(fmt1(s.max)) + '</span>' +
        '<span>Raffica ' + (s.gust != null ? esc(Math.round(s.gust)) + ' km/h' : '—') + '</span>' +
      '</div>' +
      '<button class="p-btn" data-station="' + esc(s.id) + '" data-name="' + esc(s.name) + '">Apri stazione</button>';
  }

  function webcamPopup(w) {
    return '<div class="p-name">' + esc(w.name) + '</div>' +
      (w.alt != null ? '<div class="p-sub">' + esc(w.alt) + ' m s.l.m.</div>' : '') +
      '<img class="p-img" src="' + esc(w.url) + '" alt="" data-url="' + esc(w.url) + '" data-name="' + esc(w.name) + '">' +
      '<button class="p-btn" data-url="' + esc(w.url) + '" data-name="' + esc(w.name) + '">Ingrandisci</button>';
  }

  var CAMERA_SVG =
    '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2" ' +
    'stroke-linecap="round" stroke-linejoin="round"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/>' +
    '<circle cx="12" cy="13" r="4"/></svg>';

  function render() {
    stationLayer.clearLayers();
    webcamLayer.clearLayers();

    // Le offline disegnate sotto, le online sopra
    var stations = data.stations.slice().sort(function (a, b) {
      var rank = { offline: 0, disconnected: 1, online: 2 };
      return rank[a.status] - rank[b.status];
    });
    stations.forEach(function (s) {
      var hasTemp = s.temp != null && s.status !== 'offline';
      var c = hasTemp ? tempColor(s.temp) : null;
      var style = hasTemp ? 'background:' + rgb(c) + ';color:' + textColor(c) : '';
      var icon = L.divIcon({
        className: 'ma-icon',
        html: '<div class="t-ball ' + s.status + '" style="' + style + '">' +
          (hasTemp ? esc(ballText(s.temp)) : '—') + '</div>',
        iconSize: [0, 0]
      });
      L.marker([s.lat, s.lon], { icon: icon, title: s.name, zIndexOffset: s.status === 'online' ? 1000 : 0 })
        .bindPopup(stationPopup(s), { maxWidth: 260 })
        .addTo(stationLayer);
    });

    data.webcams.forEach(function (w) {
      var icon = L.divIcon({ className: 'ma-icon', html: '<div class="cam-ball">' + CAMERA_SVG + '</div>', iconSize: [0, 0] });
      L.marker([w.lat, w.lon], { icon: icon, title: w.name })
        .bindPopup(webcamPopup(w), { maxWidth: 250 })
        .addTo(webcamLayer);
    });
    applyLayer(false);
  }

  function median(items, key) {
    var v = items.map(function (p) { return p[key]; }).sort(function (a, b) { return a - b; });
    var m = Math.floor(v.length / 2);
    return v.length % 2 ? v[m] : (v[m - 1] + v[m]) / 2;
  }

  function applyLayer(userAction) {
    var showStations = currentLayer === 'stations';
    if (showStations) { map.removeLayer(webcamLayer); stationLayer.addTo(map); }
    else { map.removeLayer(stationLayer); webcamLayer.addTo(map); }
    map.closePopup();
    document.getElementById('legend').classList.toggle('hidden', !showStations);
    document.body.classList.toggle('webcams', !showStations);

    var items = showStations ? data.stations : data.webcams;
    document.getElementById('empty').classList.toggle('hidden', items.length > 0);
    // Prima volta che si mostra un livello: centra sulla zona con più punti
    // (mediana delle coordinate) con uno zoom che non le ammassi troppo.
    if (!fitted[currentLayer] && items.length) {
      fitted[currentLayer] = true;
      var bounds = L.latLngBounds(items.map(function (p) { return [p.lat, p.lon]; }));
      var zoom = Math.max(10, Math.min(map.getBoundsZoom(bounds, false, L.point(24, 24)), 11));
      map.setView([median(items, 'lat'), median(items, 'lon')], zoom, { animate: !!userAction });
    }
  }

  // Tocchi sui pulsanti/immagini dei popup → app nativa
  document.addEventListener('click', function (e) {
    var el = e.target.closest('[data-station],[data-url]');
    if (!el || !bridge) return;
    if (el.dataset.station) bridge.openStation(el.dataset.station, el.dataset.name || '');
    else if (el.dataset.url) bridge.openImage(el.dataset.url, el.dataset.name || '');
  });

  window.maMap = {
    setData: function (d) {
      data = { stations: (d && d.stations) || [], webcams: (d && d.webcams) || [] };
      render();
    },
    setLayer: function (name) {
      currentLayer = name === 'webcams' ? 'webcams' : 'stations';
      applyLayer(true);
    },
    // Esposti per i test
    _tempColor: tempColor
  };

  if (bridge && bridge.onReady) bridge.onReady();
})();
