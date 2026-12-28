const one = selector => document.querySelector(selector);
const all = selector => Array.from(document.querySelectorAll(selector));
const nav = one('#navigation');
const trigger = one('#nav-trigger');
const narrow = matchMedia('(max-width:740px)');
function setMenu(open) {
  trigger.setAttribute('aria-expanded', String(open));
  nav.classList.toggle('open', open);
}
function fitMenu() {
  setMenu(false);
  trigger.hidden = !narrow.matches;
}
fitMenu();
narrow.addEventListener('change', fitMenu);
trigger.onclick = () => setMenu(!nav.classList.contains('open'));
document.addEventListener('click', e => {
  if (!trigger.contains(e.target)) setMenu(false);
});
document.addEventListener('keydown', e => {
  if (e.key === 'Escape' && nav.classList.contains('open')) {
    setMenu(false);
    trigger.focus();
  }
});

// Simulate the Android gesture locally without requesting a media stream.
const demo = one('.demo-panel');
const demoButton = demo.querySelector('button');
let firstTap = null;
let expiry;
function clearTap() {
  clearTimeout(expiry);
  firstTap = null;
  demoButton.textContent = demo.hasAttribute('data-muted') ? 'Double tap to unmute' : 'Mute microphone';
}
demoButton.addEventListener('click', () => {
  const muted = demo.hasAttribute('data-muted');
  const now = performance.now();
  if (muted && (firstTap === null || now - firstTap > 1500)) {
    clearTimeout(expiry);
    firstTap = now;
    demoButton.textContent = 'Tap again to unmute';
    expiry = setTimeout(clearTap, 1500);
    return;
  }
  if (muted && now - firstTap < 90) return;
  demo.toggleAttribute('data-muted', !muted);
  demo.querySelector('strong').textContent = muted ? 'Unmuted' : 'Muted';
  demo.querySelector('img').src = muted ? 'assets/mic-key.svg' : 'assets/mic_block-key.svg';
  clearTap();
});
demoButton.onblur = clearTap;
demoButton.onkeydown = e => { if (e.repeat) e.preventDefault() };
one('.demo').hidden = false;

const descriptions = {
  mic: one('.readout p').textContent,
  mic_block: 'Block microphone access through Android’s privacy switch. With Shizuku connected you can change it directly. Otherwise, open Android privacy settings.',
  lock: 'With Shizuku, keep the privacy switch blocked while the service runs. Confirm before releasing the lock. Android still controls emergency calls.',
  touch: 'Catch stray taps and swipes with an optional Accessibility shield. Hold or tap three times to unlock. The shield returns after you unlock the phone.',
  hide: 'Remove the floating button from the screen. Your current mic settings stay in place. Tap Show button in the app to bring it back.',
  exit: 'Confirm Quit app to close the floating button, stop the service and restore your previous mic settings.'
};
const dial = all('.dial button');
dial.forEach(key => key.onclick = () => {
  dial.forEach(item => item.setAttribute('aria-pressed', String(item === key)));
  one('.readout h3').textContent = key.textContent;
  one('.readout p').textContent = descriptions[key.dataset.key];
  const note = one('.readout');
  note.classList.remove('change');
  requestAnimationFrame(() => requestAnimationFrame(() => note.classList.add('change')));
});

const choices = all('[data-preview]');
const images = all('.gallery a img');
const viewer = one('#viewer');
let current = 0;
function select(index) {
  current = (index + choices.length) % choices.length;
  choices.forEach((choice, i) => {
    choice.setAttribute('aria-current', String(i === current));
    images[i].hidden = i !== current;
  });
  for (const button of all('[data-step]')) {
    button.querySelector('img').src = images[(current + Number(button.dataset.step) + images.length) % images.length].src;
  }
  one('.mobile-caption').textContent = choices[current].querySelector('span').textContent;
  const image = images[current];
  one('.gallery a.device').href = image.src;
  one('#viewer img').src = image.src;
  one('#viewer .original').href = one('#viewer .full-size').href = image.src;
  one('#viewer img').alt = image.alt;
  one('#viewer span').textContent = choices[current].querySelector('strong').textContent;
}
all('[data-step]').forEach(button => {
  button.hidden = false;
  button.onclick = () => select(current + Number(button.dataset.step));
});
select(1);
one('.protection a').onclick = () => select(choices.findIndex(choice => choice.dataset.preview === 'protection'));
choices.forEach((choice, i) => choice.onclick = e => {
  if (e.ctrlKey || e.metaKey || e.shiftKey) return;
  e.preventDefault();
  select(i);
});
if (typeof viewer.showModal === 'function') {
  all('[data-open]').forEach(button => {
    button.hidden = false;
    button.onclick = () => document.getElementById(button.dataset.open).showModal();
  });
  one('.gallery a.device').onclick = e => {
    e.preventDefault();
    viewer.showModal();
  };
  all('dialog').forEach(panel => panel.onclick = e => {
    if (e.target === panel) panel.close();
  });
  all('[data-move]').forEach(button => button.onclick = () => select(current + Number(button.dataset.move)));
  viewer.onkeydown = e => {
    if (e.key === 'ArrowRight') select(current + 1);
    if (e.key === 'ArrowLeft') select(current - 1);
  };
}
if ('IntersectionObserver' in window && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
  const observer = new IntersectionObserver(entries => {
    entries.forEach(entry => {
      if (!entry.isIntersecting) return;
      entry.target.classList.add('rise');
      observer.unobserve(entry.target);
    });
  }, {rootMargin:'0px 0px 20px 0px'});
  all('h2,.console-copy>p,.console-art,.gallery,.options a,.setup li,.setup figure,.answers details').forEach(item => {
    item.style.setProperty('--delay', (Array.from(item.parentNode.children).indexOf(item) % 4 * 65) + 'ms');
    observer.observe(item);
  });
}
