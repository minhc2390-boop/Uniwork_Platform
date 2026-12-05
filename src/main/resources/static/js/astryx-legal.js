(function () {
  'use strict';

  var STORAGE_KEY = 'uniwork_astryx_legal_mode';

  function applyTheme(root, mode, btnLabel) {
    if (!root) return;
    root.setAttribute('data-astryx-mode', mode);
    if (btnLabel) {
      btnLabel.textContent = mode === 'dark' ? 'Giao diện Sáng' : 'Giao diện Tối';
    }
  }

  document.addEventListener('DOMContentLoaded', function () {
    var root = document.getElementById('astryxLegalRoot');
    var modeBtn = document.getElementById('astryxThemeToggle');
    var btnLabel = document.getElementById('astryxThemeLabel');

    var savedMode = 'light';
    try {
      var stored = window.localStorage.getItem(STORAGE_KEY);
      if (stored === 'dark' || stored === 'light') {
        savedMode = stored;
      }
    } catch (e) {
      savedMode = 'light';
    }
    applyTheme(root, savedMode, btnLabel);

    if (modeBtn && root) {
      modeBtn.addEventListener('click', function () {
        var next = root.getAttribute('data-astryx-mode') === 'dark' ? 'light' : 'dark';
        applyTheme(root, next, btnLabel);
        try {
          window.localStorage.setItem(STORAGE_KEY, next);
        } catch (e) {}
      });
    }

    // Astryx Outline scroll-spy + sliding indicator
    var links = Array.prototype.slice.call(document.querySelectorAll('.astryx-outline-link'));
    var indicator = document.getElementById('astryxOutlineIndicator');
    var listEl = document.getElementById('astryxOutlineList');
    var sections = links
      .map(function (link) {
        var href = link.getAttribute('href');
        return href ? document.querySelector(href) : null;
      })
      .filter(Boolean);

    function syncOutline() {
      if (!sections.length) return;
      var scrollPos = window.scrollY + 140;
      var activeSec = sections[0];
      for (var i = 0; i < sections.length; i++) {
        if (sections[i].offsetTop <= scrollPos) {
          activeSec = sections[i];
        }
      }
      var activeLink = null;
      links.forEach(function (link) {
        var match = link.getAttribute('href') === '#' + activeSec.id;
        link.classList.toggle('is-active', match);
        if (match) activeLink = link;
      });

      if (indicator && listEl && activeLink) {
        indicator.style.top = activeLink.offsetTop + 'px';
        indicator.style.height = activeLink.offsetHeight + 'px';
      }
    }

    window.addEventListener('scroll', syncOutline, { passive: true });
    window.addEventListener('resize', syncOutline);
    syncOutline();
  });
})();
