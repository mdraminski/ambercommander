'use strict';
(() => {
  const views = {
    'quick-view': ['Markdown preview', 'Read formatted Markdown in the opposite panel while keeping the file list in view. Quick View also supports text, images and PDFs.'],
    'syntax-colors': ['Syntax colors in the text viewer', 'Open source code in the internal Viewer (F3) to see syntax highlighting and line numbers styled for the active Amber theme.'],
    'thumbnails-gallery': ['Resizable thumbnail grid', 'Browse images and PDF covers in one panel while keeping the file list in the other.'],
    'folder-sizes': ['Calculate and sort folder sizes', 'Calculate sizes in the active panel, then sort by Size. Folder sizes are color-coded relative to the other folders in the list.'],
    'properties': ['Folder size breakdown', 'Open Properties to see the total size and which subfolders take up the most space.'],
    'filter-files': ['Filter the active panel', 'Type part of a filename to narrow the active list. The opposite panel stays available, and you can save frequently used filters.'],
    'folder-tabs': ['Reorder folder tabs', 'Drag a folder tab left or right to change its position within the same panel.'],
    'background-tasks': ['Copy and delete in the background', 'Hide the progress dialogs to keep browsing. Copy and delete jobs can run at the same time with separate indicators in the status bar.'],
    'calculator': ['Calculate in multiple number bases', 'Evaluate an expression and copy its result in decimal, hexadecimal or binary.'],
    'dark-color': ['Amber Dark · Color', 'A dark theme with multicolor, scalable SVG icons.'],
    'dark-flat': ['Amber Dark · Flat', 'A dark theme with theme-aware monochrome icons.'],
    'light-color': ['Amber Light · Color', 'A light theme with multicolor, scalable SVG icons.'],
    'light-flat': ['Amber Light · Flat', 'A light theme with theme-aware monochrome icons.']
  };
  const controls = [...document.querySelectorAll('[data-view]')];
  const galleryControls = [...document.querySelectorAll('[data-gallery]')];
  const image = document.querySelector('#showcase-image');
  const enlarge = document.querySelector('#showcase-enlarge');
  const syntax = document.querySelector('#showcase-syntax');
  const play = document.querySelector('#showcase-play');
  let feature = 'quick-view';
  let gallery = null;
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
  let playback = 0;
  let currentView = feature;

  function selectView(key) {
    const [title, description] = views[key];
    currentView = key;
    controls.forEach(button => {
      const selected = button.dataset.view === (key === 'syntax-colors' ? 'quick-view' : key);
      button.classList.toggle('selected', selected);
      button.setAttribute('aria-pressed', String(selected));
    });
    image.src = `assets/screenshots/${key}.png`;
    image.alt = title;
    enlarge.dataset.fullImage = image.getAttribute('src');
    enlarge.dataset.caption = title;
    document.querySelector('#showcase-title').textContent = title;
    document.querySelector('#showcase-description').textContent = description;
    syntax.hidden = key !== 'quick-view' && key !== 'syntax-colors';
    syntax.setAttribute('aria-pressed', String(key === 'syntax-colors'));
    play.hidden = key !== 'folder-tabs';
    play.textContent = 'Play Tab Drag';
    if (key === 'folder-tabs' && !reducedMotion.matches) {
      playTabDrag(image);
    }
  }

  function showGallery(name) {
    gallery = name;
    galleryControls.forEach(button => {
      const open = button.dataset.gallery === name;
      button.setAttribute('aria-expanded', String(open));
      document.getElementById(button.getAttribute('aria-controls')).hidden = !open;
    });
  }

  controls.forEach(button => button.addEventListener('click', () => {
    const key = button.dataset.view;
    if (button.closest('.showcase-options') === null) {
      feature = key;
      showGallery(null);
    }
    selectView(key);
  }));

  galleryControls.forEach(button => button.addEventListener('click', () => {
    const name = button.dataset.gallery;
    showGallery(name === gallery ? null : name);
    selectView(gallery ? document.querySelector(`#showcase-${gallery} [data-view]`).dataset.view : feature);
  }));

  syntax.addEventListener('click', () => selectView(currentView === 'syntax-colors' ? 'quick-view' : 'syntax-colors'));
  function playTabDrag(target) {
    playback += 1;
    target.src = `assets/screenshots/folder-tabs-motion.png?v=2&play=${playback}`;
    target.alt = 'The Photography tab moves to the right of Documents.';
    play.textContent = 'Replay Tab Drag';
  }

  play.addEventListener('click', () => playTabDrag(image));

  const dialog = document.querySelector('#image-dialog');
  document.querySelectorAll('[data-full-image]').forEach(button => button.addEventListener('click', () => {
    const fullImage = document.querySelector('#dialog-image');
    fullImage.src = button.dataset.fullImage;
    fullImage.alt = button.dataset.caption;
    document.querySelector('#image-dialog-caption').textContent = button.dataset.caption;
    dialog.showModal();
    if (button === enlarge && currentView === 'folder-tabs' && !reducedMotion.matches) {
      playTabDrag(fullImage);
    }
    document.body.classList.add('modal-open');
  }));
  document.querySelector('#close-dialog').addEventListener('click', () => dialog.close());
  dialog.addEventListener('close', () => document.body.classList.remove('modal-open'));
  dialog.addEventListener('click', event => { if (event.target === dialog) { const box = dialog.getBoundingClientRect(); if (event.clientX < box.left || event.clientX > box.right || event.clientY < box.top || event.clientY > box.bottom) dialog.close(); } });
})();
