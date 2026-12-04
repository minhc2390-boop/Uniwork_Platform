// Lucian UX/UI Prompt #025  MIT License (c) 2026 Seokwoooo  https://lucianlabs.dev/uxui-prompt/#025
/**
 * Notched Floating Label Component (.u025)
 * Handles input label lifting into notched border gap and dynamic email validation.
 */
(function () {
  'use strict';

  var EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

  function initNotchedField(f) {
    if (!f || f._u025Inited) return;
    f._u025Inited = true;

    var input = f.querySelector('.u025-in');
    var lab = f.querySelector('.u025-lab');
    var line = f.querySelector('.u025-line');
    if (!input || !lab || !line) return;

    var isMail = f.hasAttribute('data-mail');
    var isMailOptional = f.hasAttribute('data-mail-optional');
    var msg = f.querySelector('.u025-msg');

    function isInputAutofilled() {
      try {
        return input.matches(':-webkit-autofill') || input.matches(':autofill');
      } catch (e) {
        return false;
      }
    }

    function lift() {
      var hasVal = input.value && input.value.trim().length > 0;
      var isFocused = document.activeElement === input;
      var up = isFocused || hasVal || isInputAutofilled();
      f.classList.toggle('is-up', up);

      if (up) {
        var gapWidth = Math.round(lab.offsetWidth * 0.82 + 6);
        line.style.setProperty('--gap', gapWidth + 'px');
      } else {
        line.style.setProperty('--gap', '0px');
      }
    }

    f._u025Lift = lift;

    function check(strict) {
      if (!isMail && !isMailOptional) return;
      var v = (input.value || '').trim();

      // If optional and user didn't enter '@' or email-like string, don't force email validation
      if (isMailOptional && !v.includes('@')) {
        f.classList.remove('is-ok', 'is-bad', 'is-shake');
        input.removeAttribute('aria-invalid');
        if (msg) msg.textContent = '';
        return;
      }

      var ok = EMAIL_REGEX.test(v);
      f.classList.toggle('is-ok', ok);

      if (ok || !v) {
        f.classList.remove('is-bad', 'is-shake');
        input.removeAttribute('aria-invalid');
        if (msg) msg.textContent = '';
      } else if (strict) {
        f.classList.add('is-bad');
        input.setAttribute('aria-invalid', 'true');
        if (msg) {
          msg.textContent = 'Định dạng email chưa đúng (ví dụ: name@company.com)';
        }
        f.classList.remove('is-shake');
        void f.offsetWidth; // Force reflow for shake animation restart
        f.classList.add('is-shake');
      }
    }

    input.addEventListener('focus', function () {
      f.classList.add('is-focus');
      lift();
    });

    input.addEventListener('blur', function () {
      f.classList.remove('is-focus');
      lift();
      check(true);
    });

    input.addEventListener('input', function () {
      lift();
      check(f.classList.contains('is-bad'));
    });

    input.addEventListener('change', function () {
      lift();
      check(false);
    });

    input.addEventListener('animationstart', function (e) {
      if (e.animationName === 'u025-autofill-start' || e.animationName === 'u025-autofill-cancel') {
        lift();
      }
    });

    // Run initial lift check (handles autocomplete, browser cached values, prefilled inputs)
    lift();
    if (input.value && (isMail || isMailOptional)) {
      check(false);
    }
  }

  function initAll() {
    var fields = document.querySelectorAll('.u025-f');
    for (var i = 0; i < fields.length; i++) {
      if (fields[i]._u025Inited) {
        if (fields[i]._u025Lift) fields[i]._u025Lift();
      } else {
        initNotchedField(fields[i]);
      }
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initAll);
  } else {
    initAll();
  }

  // Also rerun on window load and pageshow to catch password managers and browser autofill
  window.addEventListener('load', function () {
    setTimeout(initAll, 50);
    setTimeout(initAll, 250);
    setTimeout(initAll, 800);
  });

  window.addEventListener('pageshow', initAll);

  // Re-calculate gaps on window resize
  window.addEventListener('resize', function () {
    var upFields = document.querySelectorAll('.u025-f.is-up');
    upFields.forEach(function (f) {
      var lab = f.querySelector('.u025-lab');
      var line = f.querySelector('.u025-line');
      if (lab && line) {
        var gapWidth = Math.round(lab.offsetWidth * 0.82 + 6);
        line.style.setProperty('--gap', gapWidth + 'px');
      }
    });
  });

  window.initU025Fields = initAll;
})();
