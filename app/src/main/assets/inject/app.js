/*
 * Script iniettato all'avvio di ogni pagina di www.meteoaquilano.it aperta
 * nell'app. Il segnaposto della variabile CSS qui sotto viene sostituito
 * dall'app con il contenuto di app.css (come stringa JS).
 * Il bridge nativo (se presente) è esposto come window.MAApp.
 */
(function () {
  if (window.__maAppInjected) return;
  window.__maAppInjected = true;

  var CSS = __MA_CSS__;

  function addStyle() {
    if (document.getElementById('ma-app-style')) return true;
    // All'avvio del documento <html> potrebbe non esistere ancora.
    var root = document.head || document.documentElement;
    if (!root) return false;
    var st = document.createElement('style');
    st.id = 'ma-app-style';
    st.textContent = CSS;
    root.appendChild(st);
    return true;
  }
  if (!addStyle()) {
    var obs = new MutationObserver(function () {
      if (addStyle()) obs.disconnect();
    });
    obs.observe(document, { childList: true, subtree: true });
  }
  document.addEventListener('DOMContentLoaded', addStyle);

  // Il "tira per aggiornare" nativo va disattivato quando l'utente trascina
  // una mappa, un grafico o un contenitore scorrevole interno.
  var bridge = window.MAApp;
  function isGestureArea(el) {
    while (el && el !== document.body && el !== document.documentElement) {
      if (el.tagName === 'CANVAS') return true;
      if (el.classList && el.classList.contains('leaflet-container')) return true;
      if (el.scrollTop > 0) return true;
      el = el.parentElement;
    }
    return false;
  }
  if (bridge) {
    document.addEventListener('touchstart', function (e) {
      if (isGestureArea(e.target)) bridge.setRefreshEnabled(false);
    }, { passive: true, capture: true });
    var enable = function () { bridge.setRefreshEnabled(true); };
    document.addEventListener('touchend', enable, { passive: true, capture: true });
    document.addEventListener('touchcancel', enable, { passive: true, capture: true });
  }

  // Ancore usate dall'app: /stations#mappa e /stations#webcam aprono
  // direttamente la vista corrispondente della pagina stazioni.
  function openAnchorView() {
    var ids = { '#mappa': 'btn-map-view', '#webcam': 'btn-webcam-view' };
    var id = ids[location.hash];
    if (!id) return;
    var b = document.getElementById(id);
    if (b) b.click();
  }
  if (document.readyState === 'complete') openAnchorView();
  else window.addEventListener('load', openAnchorView);
})();
