'use strict';
(() => {
  const views = {
    'dark-color': ['AMBER DARK / AMBERCOLOR', 'Color where it counts.', 'Multicolor SVG icons and amber selections on a dark canvas. Calculated folder sizes use a relative color scale; disk usage, JVM memory and the clock stay in view.'],
    'dark-flat': ['AMBER DARK / AMBERFLAT', 'A little less noise. The same clarity.', 'Theme-aware flat icons keep the dark workspace focused. Folder-size colors help you compare entries, with disk usage, JVM memory and the clock enabled.'],
    'light-color': ['AMBER LIGHT / AMBERCOLOR', 'A brighter way to browse.', 'A light workspace with colorful, scalable SVG icons. Amber selections and relative folder-size colors bring the important details forward. All three status indicators are enabled.'],
    'light-flat': ['AMBER LIGHT / AMBERFLAT', 'Light, calm and ready for work.', 'Monochrome icons adapt to Amber Light. The same two-panel workflow, folder-size analysis and complete status indicators, with a different visual rhythm.'],
    'thumbnails': ['THUMBNAILS / AMBER DARK', 'Find it by sight.', 'Browse local artwork in a resizable grid while keeping a detailed file list beside it. Image previews and first-page PDF thumbnails share the familiar selection, marking and file actions.'],
    'quick-view': ['QUICK VIEW / FORMATTED MARKDOWN', 'Look inside. Stay in flow.', 'Read formatted Markdown in the opposite panel without opening another application. Quick View also supports text, images and PDFs, including PDF page navigation, zoom and Fit to Width.'],
    'properties': ['PROPERTIES / SIZE BREAKDOWN', 'Get to the size of the matter.', 'One cancellable folder scan gives you contents count, total size and a breakdown of the largest entries. Properties also exposes owner and permission details where the filesystem supports them.']
  };
  const controls = [...document.querySelectorAll('[data-view]')];
  const image = document.querySelector('#showcase-image');
  const enlarge = document.querySelector('#showcase-enlarge');
  function selectView(key) {
    if (!Object.hasOwn(views, key)) return;
    const [label, title, description] = views[key];
    controls.forEach(button => {
      const selected = button.dataset.view === key;
      button.classList.toggle('selected', selected);
      button.setAttribute('aria-pressed', String(selected));
    });
    image.src = `assets/screenshots/${key}.png`;
    image.alt = `${label}. ${description}`;
    enlarge.dataset.fullImage = image.getAttribute('src');
    enlarge.dataset.caption = `${label} — ${title}`;
    document.querySelector('#showcase-label').textContent = label;
    document.querySelector('#showcase-title').textContent = title;
    document.querySelector('#showcase-description').textContent = description;
  }
  controls.forEach(button => button.addEventListener('click', () => selectView(button.dataset.view)));
  document.querySelectorAll('[data-showcase]').forEach(link => link.addEventListener('click', () => selectView(link.dataset.showcase)));
  const dialog = document.querySelector('#image-dialog');
  document.querySelectorAll('[data-full-image]').forEach(button => button.addEventListener('click', () => {
    const fullImage = document.querySelector('#dialog-image');
    fullImage.src = button.dataset.fullImage;
    fullImage.alt = button.dataset.caption;
    document.querySelector('#image-dialog-caption').textContent = button.dataset.caption;
    dialog.showModal();
    document.body.classList.add('modal-open');
  }));
  document.querySelector('#close-dialog').addEventListener('click', () => dialog.close());
  dialog.addEventListener('close', () => document.body.classList.remove('modal-open'));
  dialog.addEventListener('click', event => { if (event.target === dialog) { const box = dialog.getBoundingClientRect(); if (event.clientX < box.left || event.clientX > box.right || event.clientY < box.top || event.clientY > box.bottom) dialog.close(); } });
})();
