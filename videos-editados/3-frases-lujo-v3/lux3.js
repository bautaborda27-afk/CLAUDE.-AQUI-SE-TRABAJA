const tl = gsap.timeline({ paused: true });
const B0 = "blur(0px)";
function cardIn(sel, s, e) {
  if (s > 0.01) {
    tl.fromTo(sel + " .card", { opacity: 0, y: 40, scale: 0.96, filter: "blur(12px)" },
      { opacity: 1, y: 0, scale: 1, filter: B0, duration: 0.6, ease: "expo.out" }, s);
  }
  tl.fromTo(sel + " .card", { opacity: 1, y: 0, scale: 1, filter: B0 },
    { opacity: 0, y: -14, scale: 0.98, filter: "blur(10px)", duration: 0.28, ease: "power2.in", immediateRender: false }, e - 0.28);
}
function tagIn(sel, s, e) {
  tl.fromTo(sel, { opacity: 0, y: -12 }, { opacity: 1, y: 0, duration: 0.5, ease: "expo.out" }, s);
  tl.fromTo(sel, { opacity: 1 }, { opacity: 0, duration: 0.25, ease: "power2.in", immediateRender: false }, e - 0.25);
}
function ctaAnim(s) {
  tl.fromTo("#bmp", { strokeDashoffset: 110 }, { strokeDashoffset: 0, duration: 0.9, ease: "power2.inOut", autoRound: false }, s + 0.25);
  tl.fromTo("#cta .csub", { opacity: 0, filter: "blur(6px)" }, { opacity: 1, filter: B0, duration: 0.5, ease: "power2.out" }, s + 0.6);
}
tl.fromTo("#hook .g3", { backgroundPosition: "100% 0" }, { backgroundPosition: "0% 0", duration: 1.4, ease: "power2.inOut" }, 0.25);
function lineIn(sel, t) {
  tl.fromTo(sel, { opacity: 0, y: 14, filter: "blur(8px)" }, { opacity: 1, y: 0, filter: B0, duration: 0.45, ease: "expo.out" }, t);
}

function capIn(sel, s, e) {
  tl.fromTo(sel, { opacity: 0, y: 8 }, { opacity: 1, y: 0, duration: 0.16, ease: "power3.out" }, s);
  tl.fromTo(sel, { opacity: 1 }, { opacity: 0, duration: 0.1, ease: "power2.in", immediateRender: false }, e - 0.1);
}

function heroAnim(sel, s, trT) {
  tl.fromTo(sel + " .phrase .w", { opacity: 0, y: 22, filter: "blur(9px)" },
    { opacity: 1, y: 0, filter: B0, duration: 0.5, ease: "expo.out", stagger: 0.09 }, s + 0.1);
  tl.fromTo(sel + " .g", { backgroundPosition: "100% 0" }, { backgroundPosition: "0% 0", duration: 1.2, ease: "power2.inOut" }, s + 0.5);
  tl.fromTo(sel + " .rule", { scaleX: 0 }, { scaleX: 1, duration: 0.8, ease: "expo.out" }, s + 0.4);
  tl.fromTo(sel + " .tr", { opacity: 0, filter: "blur(6px)" }, { opacity: 1, filter: B0, duration: 0.4, ease: "power2.out" }, Math.max(trT, s + 0.5));
}
