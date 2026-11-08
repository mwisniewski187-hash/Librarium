package pl.librarium.reader

import org.json.JSONArray
import org.json.JSONObject
import pl.librarium.data.ReadingHighlight
import pl.librarium.data.HighlightColors

/** User-selected range in EPUB XHTML. Paths are childNode indices, not page coordinates. */
data class EpubSelection(val quote: String, val anchorJson: String)

/**
 * App-authored JavaScript; EPUB-provided script remains disabled by Content Security Policy.
 * Persistent highlights use DOM Range and CSS Custom Highlight API when WebView supports it.
 * Fallback is safe: annotation is still accessible from the side panel if an element changed.
 */
object EpubHighlightScripts {
    fun captureSelection(): String = """
        (function(){
          try {
            var selection=window.getSelection();
            if(!selection||selection.rangeCount===0||selection.isCollapsed)return '';
            var range=selection.getRangeAt(0);
            if(!document.body.contains(range.startContainer)||
               !document.body.contains(range.endContainer))return '';
            var quote=selection.toString().replace(/\s+/g,' ').trim().slice(0,2000);
            if(quote.length<2)return '';
            function path(node) {
              var result=[];
              while(node&&node!==document.body){
                var p=node.parentNode;
                if(!p)return null;
                var idx=Array.prototype.indexOf.call(p.childNodes,node);
                if(idx<0||result.length>24)return null;
                result.unshift(idx);
                node=p;
              }
              return node===document.body?result:null;
            }
            var s=path(range.startContainer),e=path(range.endContainer);
            if(!s||!e||!s.length||!e.length)return '';
            return JSON.stringify({version:1,s:s,so:range.startOffset,
              e:e,eo:range.endOffset,quote:quote});
          } catch(e){return '';}
        })();
    """.trimIndent()

    /** WebView.evaluateJavascript serializes its JS string return as a JSON string. */
    fun readSelection(raw: String?): EpubSelection? = runCatching {
        if (raw == null || raw == "null") return@runCatching null
        val decoded = JSONArray("[" + raw + "]").optString(0)
        val o = JSONObject(decoded)
        if (o.optInt("version") != 1) return@runCatching null
        val quote = o.optString("quote").trim()
        val start = o.optJSONArray("s") ?: return@runCatching null
        val end = o.optJSONArray("e") ?: return@runCatching null
        if (quote.length !in 2..2000 || start.length() !in 1..24 ||
            end.length() !in 1..24 || o.optInt("so", -1) !in 0..1000000 ||
            o.optInt("eo", -1) !in 0..1000000) return@runCatching null
        for (path in listOf(start, end)) {
            for (i in 0 until path.length()) {
                if (path.optInt(i, -1) !in 0..100000) return@runCatching null
            }
        }
        val saved = JSONObject().put("version", 1).put("s", start)
            .put("so", o.getInt("so")).put("e", end).put("eo", o.getInt("eo"))
            .put("quote", quote).toString()
        EpubSelection(quote, saved)
    }.getOrNull()

    /** Navigate to an anchored passage without using a mutable page number. */
    fun navigateTo(highlight: ReadingHighlight, paged: Boolean): String = """
        (function(){
          try{
            var a=JSON.parse(__ANCHOR__);
            function node(path){
              if(!Array.isArray(path)||path.length<1||path.length>24)return null;
              var result=document.body;
              for(var i=0;i<path.length;i++){
                var index=path[i];
                if(!Number.isInteger(index)||index<0||index>=result.childNodes.length)return null;
                result=result.childNodes[index];
              }
              return result;
            }
            var start=node(a.s),end=node(a.e);
            if(!start||!end)return 'miss';
            var range=document.createRange();
            range.setStart(start,a.so);range.setEnd(end,a.eo);
            var clean=function(t){return (t||'').replace(/\s+/g,' ').trim()};
            if(clean(range.toString())!==clean(a.quote))return 'miss';
            var r=range.getBoundingClientRect();
            if(__PAGED__){
              var width=Math.max(1,window.innerWidth);
              var page=Math.max(0,Math.floor((r.left+window.scrollX)/width));
              window.scrollTo(page*width,0);
              return 'ok';
            }
            window.scrollTo(0,Math.max(0,Math.round(r.top+window.scrollY-20)));
            return 'ok';
          }catch(e){return 'miss'}
        })();
    """.trimIndent().replace("__ANCHOR__", JSONObject.quote(highlight.anchor))
        .replace("__PAGED__", if (paged) "true" else "false")

    /** Only paints marks in the current chapter, with bounded work and strict color palette. */
    fun render(highlights: List<ReadingHighlight>, chapter: Int): String {
        val array = JSONArray()
        for (mark in highlights.asSequence().filter { it.chapter == chapter }.take(250)) {
            val anchor = runCatching { JSONObject(mark.anchor) }.getOrNull() ?: continue
            if (anchor.optInt("version") != 1) continue
            val color = HighlightColors.normalize(mark.color)
            array.put(JSONObject().put("a", anchor).put("color", color))
        }
        return """
            (function() {
              try {
                var data=JSON.parse(__DATA__);
                if(!window.CSS||!CSS.highlights||typeof Highlight==='undefined')return 'unsupported';
                var palette=['gold','mint','rose','blue'], grouped={};
                palette.forEach(function(color){CSS.highlights.delete('librarium-'+color);grouped[color]=[];});
                function locate(indices){
                  if(!Array.isArray(indices)||indices.length<1||indices.length>24)return null;
                  var node=document.body;
                  for(var i=0;i<indices.length;i++){
                    var index=indices[i];
                    if(!Number.isInteger(index)||index<0||index>=node.childNodes.length)return null;
                    node=node.childNodes[index];
                  }
                  return node;
                }
                function normalized(text){return (text||'').replace(/\s+/g,' ').trim();}
                var painted=0;
                data.forEach(function(item){
                  try {
                    var a=item.a,start=locate(a.s),end=locate(a.e);
                    if(!start||!end||!a.quote)return;
                    var range=document.createRange();
                    range.setStart(start,a.so);range.setEnd(end,a.eo);
                    if(normalized(range.toString())!==normalized(a.quote))return;
                    var color=palette.indexOf(item.color)>=0?item.color:'gold';
                    grouped[color].push(range);painted++;
                  } catch(ignore){}
                });
                palette.forEach(function(color){
                  if(grouped[color].length)CSS.highlights.set('librarium-'+color,
                    new Highlight(...grouped[color]));
                });
                return String(painted);
              } catch(ignore){return 'error';}
            })();
        """.trimIndent().replace("__DATA__", JSONObject.quote(array.toString()))
    }
}
