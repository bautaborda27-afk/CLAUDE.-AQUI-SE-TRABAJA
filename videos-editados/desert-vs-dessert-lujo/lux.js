const tl = gsap.timeline({ paused: true });
const B0 = "blur(0px)";
const SHRUNK = { scale: 0.62, y: -40, clipPath: "inset(0px round 46px)" };
const FULL = { scale: 1, y: 0, clipPath: "inset(0px round 0px)" };
gsap.set("#cam", SHRUNK); gsap.set("#frame", { opacity: 1 });
function modeIn(a, instant) {
  if (instant) {
    tl.set("#cam", SHRUNK, 0);
    tl.set("#frame", { opacity: 1 }, 0);
    return;
  }
  tl.fromTo("#cam", FULL, Object.assign({}, SHRUNK, { duration: 0.65, ease: "power3.inOut", immediateRender: false }), a - 0.5);
  tl.fromTo("#frame", { opacity: 0 }, { opacity: 1, duration: 0.35, ease: "power2.out", immediateRender: false }, a + 0.1);
}
function modeOut(b) {
  tl.fromTo("#frame", { opacity: 1 }, { opacity: 0, duration: 0.2, ease: "power2.in", immediateRender: false }, b - 0.35);
  tl.fromTo("#cam", SHRUNK, Object.assign({}, FULL, { duration: 0.6, ease: "power3.inOut", immediateRender: false }), b - 0.3);
}
function blockIn(sel, s, e) {
  if (s > 0.01) {
    tl.fromTo(sel + " .tb", { opacity: 0, y: 24, filter: "blur(12px)" }, { opacity: 1, y: 0, filter: B0, duration: 0.6, ease: "expo.out" }, s);
  }
  tl.fromTo(sel + " .tb", { opacity: 1, y: 0, filter: B0 }, { opacity: 0, y: -16, filter: "blur(10px)", duration: 0.28, ease: "power2.in", immediateRender: false }, e - 0.28);
}
function heroAnim(sel, s, trT) {
  tl.fromTo(sel + " .phrase .w", { opacity: 0, y: 22, filter: "blur(9px)" },
    { opacity: 1, y: 0, filter: B0, duration: 0.5, ease: "expo.out", stagger: 0.09 }, s + 0.12);
  tl.fromTo(sel + " .g", { backgroundPosition: "100% 0" }, { backgroundPosition: "0% 0", duration: 1.2, ease: "power2.inOut" }, s + 0.5);
  tl.fromTo(sel + " .rule", { scaleX: 0 }, { scaleX: 1, duration: 0.8, ease: "expo.out" }, s + 0.4);
  tl.fromTo(sel + " .tr", { opacity: 0, filter: "blur(6px)" }, { opacity: 1, filter: B0, duration: 0.4, ease: "power2.out" }, Math.max(trT, s + 0.5));
}
function lineIn(sel, t) {
  tl.fromTo(sel, { opacity: 0, y: 14, filter: "blur(8px)" }, { opacity: 1, y: 0, filter: B0, duration: 0.45, ease: "expo.out" }, t);
}
function capIn(sel, s, e) {
  tl.fromTo(sel, { opacity: 0, y: 8 }, { opacity: 1, y: 0, duration: 0.16, ease: "power3.out" }, s);
  tl.fromTo(sel, { opacity: 1 }, { opacity: 0, duration: 0.1, ease: "power2.in", immediateRender: false }, e - 0.1);
}
function ctaAnim(s) {
  tl.fromTo("#cta .dim", { opacity: 0 }, { opacity: 1, duration: 0.6, ease: "power2.inOut" }, s);
  tl.fromTo("#bmp", { strokeDashoffset: 110 }, { strokeDashoffset: 0, duration: 0.9, ease: "power2.inOut", autoRound: false }, s + 0.2);
  tl.fromTo("#cta .cbig", { opacity: 0, y: 20, filter: "blur(10px)" }, { opacity: 1, y: 0, filter: B0, duration: 0.7, ease: "expo.out" }, s + 0.35);
  tl.fromTo("#cta .csub", { opacity: 0, filter: "blur(6px)" }, { opacity: 1, filter: B0, duration: 0.5, ease: "power2.out" }, s + 0.75);
}
function sweep(sel, t) {
  tl.fromTo(sel, { backgroundPosition: "100% 0" }, { backgroundPosition: "0% 0", duration: 1.1, ease: "power2.inOut" }, t);
}
function hookAnim(meanT) {
  sweep("#hw2 .g", 0.25);
  tl.fromTo(["#hm1", "#hm2"], { opacity: 0, x: -10, filter: "blur(6px)" },
    { opacity: 1, x: 0, filter: B0, duration: 0.45, ease: "expo.out", stagger: 0.35 }, meanT);
}
function pronAnim(sel, s, stT, reps) {
  tl.fromTo(sel + " .word", { opacity: 0, y: 16, filter: "blur(8px)" }, { opacity: 1, y: 0, filter: B0, duration: 0.5, ease: "expo.out" }, s + 0.1);
  tl.fromTo([sel + " .syls .syl", sel + " .syls .sdot"], { opacity: 0, y: 22, filter: "blur(9px)" },
    { opacity: 1, y: 0, filter: B0, duration: 0.5, ease: "expo.out", stagger: 0.08 }, s + 0.25);
  tl.fromTo(sel + " .rule", { scaleX: 0 }, { scaleX: 1, duration: 0.8, ease: "expo.out" }, s + 0.45);
  tl.fromTo(sel + " .tr", { opacity: 0, filter: "blur(6px)" }, { opacity: 1, filter: B0, duration: 0.4, ease: "power2.out" }, s + 0.6);
  // el acento: la sílaba tónica pasa a dorado y crece, las átonas se apagan
  tl.fromTo(sel + " .gd", { opacity: 0 }, { opacity: 1, duration: 0.45, ease: "power2.out" }, stT);
  tl.fromTo(sel + " .un", { opacity: 1 }, { opacity: 0.42, duration: 0.45, ease: "power2.out", immediateRender: false }, stT);
  tl.fromTo(sel + " .st", { scale: 1 }, { scale: 1.1, duration: 0.5, ease: "expo.out" }, stT);
  tl.fromTo(sel + " .gd", { backgroundPosition: "100% 0" }, { backgroundPosition: "0% 0", duration: 1.1, ease: "power2.inOut" }, stT + 0.1);
  // pulso en cada vez que lo dice
  reps.forEach(function (t) {
    tl.fromTo(sel + " .st", { scale: 1.1 }, { scale: 1.2, duration: 0.14, ease: "power2.out", immediateRender: false }, t);
    tl.fromTo(sel + " .st", { scale: 1.2 }, { scale: 1.1, duration: 0.4, ease: "power2.inOut", immediateRender: false }, t + 0.14);
  });
}
