/* HAM 工具合集 · 官网 v2.0 交互层
   主题 / 导航 / 揭示动画 / 滚动叙事 / 数字计数 / 无障碍降级 */
(function () {
  'use strict';

  var root = document.documentElement;
  var KEY = 'ham-theme';
  var reduce = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  var mq = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)');
  var staticMode = /(?:^|[?&])static=1(?:&|$)/.test(location.search) || reduce;
  var clamp = function (v, a, b) { return v < a ? a : (v > b ? b : v); };
  if (staticMode) root.style.scrollBehavior = 'auto';

  /* ---- 主题（与法务页共用同一偏好键） -------------------------------- */
  function stored() { try { return localStorage.getItem(KEY); } catch (e) { return null; } }
  function save(v) { try { localStorage.setItem(KEY, v); } catch (e) {} }
  function current() { return root.getAttribute('data-theme') === 'dark' ? 'dark' : 'light'; }
  function paint(v) {
    root.setAttribute('data-theme', v);
    document.querySelectorAll('[data-theme-toggle]').forEach(function (b) {
      var use = b.querySelector('use');
      if (use) use.setAttribute('href', v === 'dark' ? '#i-sun' : '#i-moon');
      var label = v === 'dark' ? '切换到浅色主题' : '切换到深色主题';
      b.setAttribute('aria-label', label);
      b.setAttribute('title', label);
    });
  }
  paint(current());
  document.querySelectorAll('[data-theme-toggle]').forEach(function (b) {
    b.addEventListener('click', function () {
      var next = current() === 'dark' ? 'light' : 'dark';
      save(next); paint(next);
    });
  });
  if (mq) {
    var onScheme = function (e) { if (!stored()) paint(e.matches ? 'dark' : 'light'); };
    if (mq.addEventListener) mq.addEventListener('change', onScheme);
    else if (mq.addListener) mq.addListener(onScheme);
  }

  /* ---- 移动端菜单 ---------------------------------------------------- */
  var toggle = document.querySelector('[data-nav-toggle]');
  var menu = document.querySelector('.m-menu');
  function setMenu(open) {
    if (!menu || !toggle) return;
    menu.classList.toggle('is-open', open);
    toggle.setAttribute('aria-expanded', String(open));
    var use = toggle.querySelector('use');
    if (use) use.setAttribute('href', open ? '#i-close' : '#i-menu');
  }
  if (toggle) toggle.addEventListener('click', function () {
    setMenu(!menu.classList.contains('is-open'));
  });
  if (menu) menu.addEventListener('click', function (e) {
    if (e.target.closest && e.target.closest('a')) setMenu(false);
  });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') setMenu(false); });

  /* ---- 进入视口时揭示 ------------------------------------------------ */
  var reveals = [].slice.call(document.querySelectorAll('[data-reveal]'));
  if ('IntersectionObserver' in window && !staticMode) {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (en) {
        if (!en.isIntersecting) return;
        en.target.classList.add('is-in');
        io.unobserve(en.target);
      });
    }, { rootMargin: '0px 0px -7% 0px', threshold: 0.05 });
    reveals.forEach(function (el) { io.observe(el); });
  } else {
    reveals.forEach(function (el) { el.classList.add('is-in'); });
  }
  window.setTimeout(function () {
    document.querySelectorAll('[data-reveal]:not(.is-in)').forEach(function (el) {
      if (el.getBoundingClientRect().top < window.innerHeight) el.classList.add('is-in');
    });
  }, 1400);

  /* ---- 数字滚动计数 -------------------------------------------------- */
  function runCount(el) {
    var target = parseFloat(el.getAttribute('data-count'));
    if (!isFinite(target)) return;
    if (reduce) { el.textContent = String(target); return; }
    var dur = 1400, t0 = 0;
    function step(ts) {
      if (!t0) t0 = ts;
      var p = clamp((ts - t0) / dur, 0, 1);
      var e = 1 - Math.pow(1 - p, 3);
      el.textContent = String(Math.round(target * e));
      if (p < 1) requestAnimationFrame(step);
      else el.textContent = String(target);
    }
    requestAnimationFrame(step);
  }
  var counters = [].slice.call(document.querySelectorAll('[data-count]'));
  if (staticMode) {
    counters.forEach(function (el) { el.textContent = el.getAttribute('data-count'); });
  } else if ('IntersectionObserver' in window) {
    var cio = new IntersectionObserver(function (entries) {
      entries.forEach(function (en) {
        if (!en.isIntersecting) return;
        runCount(en.target); cio.unobserve(en.target);
      });
    }, { threshold: 0.5 });
    counters.forEach(function (el) { cio.observe(el); });
  } else {
    counters.forEach(runCount);
  }

  /* ---- 装饰：信号柱高度 ---------------------------------------------- */
  var heights = [34, 52, 41, 68, 58, 82, 47, 72, 38, 63, 88, 55, 70, 44];
  document.querySelectorAll('.signal-card__bars').forEach(function (box) {
    [].slice.call(box.children).forEach(function (bar, i) {
      bar.style.height = heights[i % heights.length] + '%';
    });
  });

  /* ---- 滚动叙事：sticky 场景按进度切幕 ------------------------------- */
  var scenes = [].slice.call(document.querySelectorAll('[data-scene]'));
  function updateScenes() {
    if (staticMode || window.innerWidth <= 900) return;
    var vh = window.innerHeight;
    scenes.forEach(function (sc) {
      var rect = sc.getBoundingClientRect();
      if (rect.bottom < 0 || rect.top > vh) return;
      var total = sc.offsetHeight - vh;
      if (total <= 0) return;
      var p = clamp(-rect.top / total, 0, 1);
      sc.style.setProperty('--p', p.toFixed(4));
      if (!sc.classList.contains('is-ready')) sc.classList.add('is-ready');
      var acts = [].slice.call(sc.querySelectorAll('.act'));
      var layers = [].slice.call(sc.querySelectorAll('[data-layer]'));
      var meters = [].slice.call(sc.querySelectorAll('.pin__meter i'));
      var n = acts.length || 1;
      var idx = Math.min(n - 1, Math.floor(p * n));
      acts.forEach(function (a, i) { a.classList.toggle('is-active', i === idx); });
      layers.forEach(function (l, i) { l.classList.toggle('is-active', i === idx % Math.max(layers.length, 1)); });
      meters.forEach(function (m, i) { m.classList.toggle('is-active', i === idx); });
    });
  }

  /* ---- 顶栏 / 进度条 / 返回顶部 -------------------------------------- */
  var bar = document.querySelector('.m-bar');
  var progress = document.querySelector('.m-progress');
  var backTop = document.querySelector('.back-top');
  var ticking = false;
  function onScroll() {
    if (ticking) return;
    ticking = true;
    requestAnimationFrame(function () {
      var y = window.scrollY || window.pageYOffset || 0;
      var max = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
      if (bar) bar.classList.toggle('is-scrolled', y > 8);
      if (progress) progress.style.width = (clamp(y / max, 0, 1) * 100).toFixed(2) + '%';
      if (backTop) backTop.classList.toggle('is-visible', y > 700);
      updateScenes();
      ticking = false;
    });
  }
  window.addEventListener('scroll', onScroll, { passive: true });
  window.addEventListener('resize', onScroll, { passive: true });
  onScroll();
  if (backTop) backTop.addEventListener('click', function () {
    window.scrollTo({ top: 0, behavior: reduce ? 'auto' : 'smooth' });
  });

  /* ---- FAQ：一次只展开一条 ------------------------------------------- */
  var faq = document.querySelector('.faq');
  if (faq) faq.addEventListener('toggle', function (e) {
    if (e.target.tagName !== 'DETAILS' || !e.target.open) return;
    faq.querySelectorAll('details[open]').forEach(function (d) {
      if (d !== e.target) d.open = false;
    });
  }, true);

  /* ---- 杂项 ---------------------------------------------------------- */
  document.querySelectorAll('[data-year]').forEach(function (el) {
    el.textContent = new Date().getFullYear();
  });
})();
