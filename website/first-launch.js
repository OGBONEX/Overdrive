(() => {
  const root = document.querySelector('#launch-checklist');
  if (!root) return;
  const boxes = [...root.querySelectorAll('input[type="checkbox"]')];
  const bar = root.querySelector('progress');
  const status = root.querySelector('[role="status"]');
  const key = 'overdrive-first-launch-v1';
  function render(save) {
    const done = boxes.filter(box => box.checked).length;
    bar.value = done;
    status.textContent = done === boxes.length ? 'All set for your first launch!' : done + ' of ' + boxes.length + ' steps completed';
    if (save) { try { localStorage.setItem(key, JSON.stringify(boxes.map(b => b.checked))); } catch {} }
  }
  try {
    const saved = JSON.parse(localStorage.getItem(key));
    if (Array.isArray(saved)) boxes.forEach((b, i) => { b.checked = saved[i] === true; });
  } catch {}
  root.addEventListener('change', () => render(true));
  root.querySelector('button').addEventListener('click', () => { boxes.forEach(b => { b.checked = false; }); render(true); });
  render(false);
})();