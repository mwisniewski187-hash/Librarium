package pl.librarium.reader

/** Trusted host-side JavaScript: never interpolates EPUB content or untrusted strings. */
object PageTurnScript {
    fun build(page: Int, animation: Int, durationMs: Int, direction: Int): String {
        val target = page.coerceIn(0, 100000)
        val mode = animation.coerceIn(0, 2)
        val duration = durationMs.coerceIn(120, 850)
        val sign = if (direction < 0) -1 else 1
        return """
        (function() {
            var target = $target * window.innerWidth;
            var mode = $mode;
            var duration = $duration;
            var sign = $sign;
            if (window.__librariumFrame) cancelAnimationFrame(window.__librariumFrame);
            window.__librariumFrame = 0;
            var previous = document.getElementById('librarium-page-turn-effect');
            if (previous) previous.remove();
            if (mode === 0 || typeof requestAnimationFrame !== 'function' ||
                (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)) {
                window.scrollTo(target, 0);
                return;
            }
            var start = window.scrollX || document.documentElement.scrollLeft || 0;
            var delta = target - start;
            if (Math.abs(delta) < 1) { window.scrollTo(target, 0); return; }
            var overlay = null;
            if (mode === 2) {
                overlay = document.createElement('div');
                overlay.id = 'librarium-page-turn-effect';
                overlay.setAttribute('aria-hidden', 'true');
                overlay.style.cssText =
                    'position:fixed;top:0;bottom:0;z-index:2147483646;' +
                    'width:49%;pointer-events:none;will-change:transform,opacity;' +
                    'backface-visibility:hidden;transform-style:preserve-3d;' +
                    'background:linear-gradient(' + (sign > 0 ? '90deg' : '270deg') +
                    ',rgba(0,0,0,0),rgba(0,0,0,.13) 85%,rgba(255,255,255,.08));';
                overlay.style[sign > 0 ? 'right' : 'left'] = '0px';
                overlay.style.transformOrigin = sign > 0 ? 'left center' : 'right center';
                document.documentElement.appendChild(overlay);
            }
            var began = 0;
            var epoch = (window.__librariumEpoch || 0) + 1;
            window.__librariumEpoch = epoch;
            function tick(now) {
                if (window.__librariumEpoch !== epoch) {
                    if (overlay) overlay.remove();
                    return;
                }
                if (!began) began = now;
                var t = Math.min(1, Math.max(0, (now - began) / duration));
                var eased = t < .5 ? 4 * t * t * t :
                    1 - Math.pow(-2 * t + 2, 3) / 2;
                window.scrollTo(start + delta * eased, 0);
                if (overlay) {
                    var angle = (sign > 0 ? -1 : 1) * 70 * eased;
                    overlay.style.transform = 'perspective(1100px) rotateY(' + angle + 'deg)';
                    overlay.style.opacity = String(Math.sin(Math.PI * t) * .82);
                }
                if (t < 1) {
                    window.__librariumFrame = requestAnimationFrame(tick);
                } else {
                    window.__librariumFrame = 0;
                    window.scrollTo(target, 0);
                    if (overlay) overlay.remove();
                }
            }
            window.__librariumFrame = requestAnimationFrame(tick);
        })();
        """.trimIndent()
    }

    fun cancel(): String =
        "(function(){window.__librariumEpoch=(window.__librariumEpoch||0)+1;" +
            "if(window.__librariumFrame)cancelAnimationFrame(window.__librariumFrame);" +
            "var e=document.getElementById('librarium-page-turn-effect');if(e)e.remove()})()"
}
