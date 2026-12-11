package pl.librarium.reader

import org.json.JSONArray
import org.json.JSONObject
import pl.librarium.data.ReaderNote

/**
 * Decorate only exact quotes from the current chapter. EPUB content is script-free;
 * the reader injects trusted JS with JSON-escaped metadata after layout restoration.
 */
object ReadingHighlights {
    fun script(notes: List<ReaderNote>, chapter: Int): String {
        val payload = JSONArray()
        notes.asSequence().filter { it.chapter == chapter && it.quote.isNotBlank() }
            .take(80).forEach { n ->
                payload.put(JSONObject().apply {
                    put("quote", n.quote.take(600))
                    put("color", when(n.highlightColor) {
                        "mint" -> "#9dd8bd"
                        "rose" -> "#f3aebc"
                        "blue" -> "#a5c9f3"
                        else -> "#ffe08a"
                    })
                })
            }
        return """
            (function(){
              document.querySelectorAll('mark[data-librarium-highlight]').forEach(function(n){
                n.replaceWith(document.createTextNode(n.textContent||''));
              });
              document.body.normalize();
              var items = $payload;
              for(var i=0;i<items.length;i++){
                var q=items[i].quote;
                if(!q || q.length>600)continue;
                var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);
                var nodes=[];
                while(walker.nextNode() && nodes.length<20000)nodes.push(walker.currentNode);
                var matched=0;
                for(var j=0;j<nodes.length && matched<12;j++){
                  var node=nodes[j];
                  if(!node.parentElement || node.parentElement.closest('script,style,mark'))continue;
                  var at=node.textContent.indexOf(q);
                  if(at<0)continue;
                  var range=document.createRange();
                  range.setStart(node,at);
                  range.setEnd(node,at+q.length);
                  var mark=document.createElement('mark');
                  mark.setAttribute('data-librarium-highlight','true');
                  mark.style.background=items[i].color;
                  mark.style.color='#20221d';
                  mark.style.webkitTextFillColor='#20221d';
                  mark.style.borderRadius='2px';
                  try{range.surroundContents(mark);matched++}catch(e){}
                }
              }
            })();
        """.trimIndent()
    }
}
