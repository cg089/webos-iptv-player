/* Android-Anpassungen, laedt vor app.js: <video> -> nativer Player, Fernbedienung, Menue-Taste. */
(function () {
  'use strict';
  var A = window.Android;
  function $(id) { return document.getElementById(id); }

  // ------------------------------------------------ Player
  // Das <video>-Element wird durch ein leeres <div> ersetzt, das dieselben Aufrufe annimmt.
  var old = $('video');
  var video = document.createElement('div');
  video.id = 'video';
  old.parentNode.replaceChild(video, old);

  var serial = 0;
  Object.defineProperty(video, 'src', {
    get: function () { return video.getAttribute('src') || ''; },
    set: function (v) { video.setAttribute('src', v); }
  });
  video.load = function () {
    var s = video.firstChild;
    var url = s ? s.src : video.src;
    serial++;
    if (url) A.load(serial, url, s ? s.type : ''); else A.stop();
  };
  video.play = function () { A.play(); };
  video.pause = function () { A.pause(); };

  window.__video = function (id, type) {
    if (id !== serial) return;
    var target = video;
    if (type === 'error' && video.firstChild) target = video.firstChild;
    var handler = target['on' + type];
    if (handler) handler.call(target);
  };

  window.PalmSystem = { platformBack: function () { A.exit(); } };

  // ------------------------------------------------ Tasten
  function send(code) {
    var ev = document.createEvent('Event');
    ev.initEvent('keydown', true, true);
    Object.defineProperty(ev, 'keyCode', { get: function () { return code; } });
    (document.activeElement || document.body).dispatchEvent(ev);
  }

  // Die Fire-TV-Fernbedienung hat keine Farbtasten: die Menue-Taste bietet sie zur Auswahl an.
  var menu = null, entries = [], focus = 0;

  function renderMenu() {
    for (var i = 0; i < entries.length; i++) menu.childNodes[i].className = i === focus ? 'focus' : '';
  }

  function closeMenu() {
    menu.parentNode.removeChild(menu);
    menu = null;
  }

  function openMenu() {
    var player = !$('screenPlayer').hidden;
    if (!player && $('screenBrowse').hidden) return;
    entries = [
      [403, 'Favorit an/aus'],
      [404, player ? 'Voriger Sender' : 'Zuletzt gesehener Sender'],
      [405, player ? 'Neu verbinden' : 'Neu laden'],
      [406, player ? 'Programmdetails' : 'Suche']
    ];
    menu = document.createElement('div');
    menu.id = 'androidMenu';
    for (var i = 0; i < entries.length; i++) {
      var row = document.createElement('div');
      row.textContent = entries[i][1];
      menu.appendChild(row);
    }
    focus = 0;
    document.body.appendChild(menu);
    renderMenu();
  }

  window.__key = function (code) {
    if (!menu) {
      if (code === 93) openMenu(); else send(code);
      return;
    }
    if (code === 38) focus = (focus + entries.length - 1) % entries.length;
    else if (code === 40) focus = (focus + 1) % entries.length;
    else if (code === 13) { var c = entries[focus][0]; closeMenu(); return send(c); }
    else if (code === 461 || code === 93) return closeMenu();
    renderMenu();
  };

  document.addEventListener('focusin', function (ev) {
    if (ev.target.tagName === 'INPUT') setTimeout(function () { A.showKeyboard(); }, 100);
  });
})();
