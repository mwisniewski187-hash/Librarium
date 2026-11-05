package pl.librarium.reader

import org.json.JSONArray
import org.json.JSONObject

/**
 * Content-oriented fallback locator for the existing script-restricted EPUB WebView reader.
 *
 * Not an EPUB CFI: it anchors to a stable XHTML block index plus text fingerprint and is
 * preferable to a page fraction when typography, orientation or window size changes.
 * If the XHTML block disappeared, restoring returns "miss" and the reader falls back
 * to its existing fractional locator rather than jumping to unrelated text.
 */
data class EpubTextAnchor(val chapter: Int, val blockIndex: Int, val snippet: String) {
    fun encode(): String = JSONObject()
        .put("version", 1).put("chapter", chapter)
        .put("block", blockIndex).put("snippet", snippet).toString()
}

object EpubAnchors {
    private const val SELECTOR = "p,li,blockquote,h1,h2,h3,h4,h5,h6"
    fun parse(raw: String?, currentChapter: Int): EpubTextAnchor? {
        return runCatching {
            val o = JSONObject(raw ?: return@runCatching null)
            if (o.optInt("version") != 1 || o.optInt("chapter") != currentChapter)
                return@runCatching null
            val index = o.optInt("block", -1)
            val snippet = o.optString("snippet").trim()
            if (index < 0 || index > 200_000 || snippet.length !in 4..96)
                return@runCatching null
            EpubTextAnchor(currentChapter, index, snippet)
        }.getOrNull()
    }

    /** evaluateJavascript returns a JSON-encoded JS string containing our JSON payload. */
    fun parseJavascriptResult(raw: String?, chapter: Int): EpubTextAnchor? = runCatching {
        val plain = JSONArray("[" + (raw ?: "null") + "]").optString(0)
        parse(JSONObject(plain).put("chapter", chapter).toString(), chapter)
    }.getOrNull()

    fun captureScript(): String = """
      (function(){
        var nodes=document.querySelectorAll('__SELECTOR__');
        var best=-1,score=1e12;
        for(var i=0;i<nodes.length;i++){
          var txt=(nodes[i].textContent||'').replace(/\s+/g,' ').trim();
          if(txt.length<4)continue;
          var rects=nodes[i].getClientRects();
          for(var j=0;j<rects.length;j++){
            var r=rects[j];
            if(r.right<=0||r.left>=innerWidth||r.bottom<=0||r.top>=innerHeight)continue;
            var candidate=Math.max(0,r.top)+Math.max(0,r.left)*.08;
            if(candidate<score){best=i;score=candidate}
          }
        }
        if(best<0)return '';
        var text=(nodes[best].textContent||'').replace(/\s+/g,' ').trim().slice(0,72);
        return JSON.stringify({version:1,block:best,snippet:text});
      })();
    """.trimIndent().replace("__SELECTOR__", SELECTOR)

    /** Returns a page index for paged mode or "ok" for continuous mode. */
    fun restoreScript(anchor: EpubTextAnchor, paged: Boolean): String = """
      (function(){
        var nodes=document.querySelectorAll('__SELECTOR__');
        var wanted=__TEXT__,expected=__INDEX__,item=null;
        function text(el){return (el.textContent||'').replace(/\s+/g,' ').trim()}
        if(expected>=0&&expected<nodes.length&&text(nodes[expected]).startsWith(wanted))item=nodes[expected];
        if(!item){
          for(var i=0;i<nodes.length;i++){
            if(text(nodes[i]).startsWith(wanted)){item=nodes[i];break}
          }
        }
        if(!item)return 'miss';
        var rects=item.getClientRects(),rect=rects.length?rects[0]:item.getBoundingClientRect();
        if(__PAGED__){
          var step=Math.max(1,innerWidth);
          var index=Math.max(0,Math.floor((rect.left+window.scrollX)/step));
          window.scrollTo(index*step,0);
          return String(index);
        }
        window.scrollTo(0,Math.max(0,Math.round(rect.top+window.scrollY-20)));
        return 'ok';
      })();
    """.trimIndent()
        .replace("__SELECTOR__", SELECTOR)
        .replace("__TEXT__", JSONObject.quote(anchor.snippet))
        .replace("__INDEX__", anchor.blockIndex.toString())
        .replace("__PAGED__", if (paged) "true" else "false")
}
