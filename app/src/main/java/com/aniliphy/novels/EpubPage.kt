package com.aniliphy.novels

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

data class PageStyle(
    val paged: Boolean,
    val fontSize: Int,
    val font: NovelFont,
    val lineSpacing: Float,
    val marginDp: Int,
    val topDp: Int,
    val bottomDp: Int,
    val justified: Boolean,
    val background: String,
    val ink: String,
    val illustrations: Boolean,
    /** The sentence being read aloud. */
    val highlight: String = "rgba(45,226,201,.35)",
    /** Columns side by side on each page (two on a wide screen); the place is still a fraction of the chapter. */
    val columns: Int = 1,
) {
    fun css(): String = buildString {
        val height = topDp + bottomDp
        append("html{background:$background !important;margin:0 !important;padding:0 !important;}")
        append("body{background:$background !important;color:$ink !important;margin:0 !important;")
        append("font-size:${fontSize}px !important;box-sizing:border-box !important;")
        append("padding:${topDp}px ${marginDp}px ${bottomDp}px ${marginDp}px !important;")
        if (paged) {
            append("height:100vh !important;width:100vw !important;")
            // Each screen is [columns] columns and the gaps between them, so a page is still one screen wide.
            val column = if (columns > 1) "calc((100vw - ${marginDp * 2 * columns}px) / $columns)" else "calc(100vw - ${marginDp * 2}px)"
            append("column-width:$column !important;column-gap:${marginDp * 2}px !important;")
            append("column-fill:auto !important;}")
            append("html{height:100vh !important;width:100vw !important;overflow:hidden !important;}")
        } else {
            append("max-width:100vw !important;overflow-x:hidden !important;}")
        }
        append("body *{color:inherit !important;background-color:transparent !important;")
        append("line-height:$lineSpacing !important;max-width:100% !important;}")
        when (font) {
            NovelFont.Serif -> append("body,body *{font-family:serif !important;}")
            NovelFont.SansSerif -> append("body,body *{font-family:sans-serif !important;}")
            NovelFont.Book -> Unit
        }
        if (justified) {
            append("p,li,blockquote{text-align:justify !important;hyphens:auto !important;}")
        } else {
            append("p,li,blockquote{text-align:left !important;}")
        }
        if (illustrations) {
            append("img,svg{max-width:100% !important;height:auto;max-height:calc(100vh - ${height}px) !important;")
            append("object-fit:contain;break-inside:avoid;}")
        } else {
            append("img,svg,image{display:none !important;}")
        }
        append(".aniliphy-say{background-color:$highlight !important;box-shadow:0 0 0 2px $highlight;border-radius:2px;")
        append("-webkit-box-decoration-break:clone;box-decoration-break:clone;}")
        append("a{text-decoration:none !important;}")
        append("a[href]{text-decoration:underline !important;}")
    }
}

object EpubPage {
    const val HOST = "book.local"
    const val ORIGIN = "https://$HOST"

    private val CSP = "default-src 'none'; img-src $ORIGIN data:; style-src $ORIGIN 'unsafe-inline'; font-src $ORIGIN data:"
    private val VOID = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr", "image",
    )
    private val OUTSIDE_LINK = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val SELF_CLOSED = Regex("<([a-zA-Z][\\w:-]*)((?:\\s[^<>]*?)?)\\s*/>")
    private val SVG_IMAGE = Regex(
        "<svg\\b[^>]*>\\s*<image\\b[^>]*?(?:xlink:)?href=[\"']([^\"']+)[\"'][^>]*?(?:/>|>\\s*</image>)\\s*</svg>",
        RegexOption.IGNORE_CASE,
    )

    fun prepare(html: String, style: PageStyle, language: String = "en"): String {
        val document = cleaned(html)
        ReadAloudText.mark(document, ReadAloudText.locale(document))
        val head = document.head()
        head.prependElement("meta").attr("name", "viewport")
            .attr("content", "width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no")
        head.prependElement("meta").attr("http-equiv", "Content-Security-Policy").attr("content", CSP)
        head.prependElement("meta").attr("charset", "utf-8")
        head.appendElement("style").attr("id", "aniliphy-reader").appendChild(org.jsoup.nodes.DataNode(style.css()))
        if (document.selectFirst("html")?.hasAttr("lang") != true) document.selectFirst("html")?.attr("lang", language)
        document.outputSettings().syntax(Document.OutputSettings.Syntax.html).prettyPrint(false)
        return "<!doctype html>" + document.selectFirst("html")!!.outerHtml()
    }

    /** What reading aloud says for a chapter: the same sentences, in the same order, that [prepare] marks. */
    fun spoken(html: String): List<Spoken> {
        val document = cleaned(html)
        return ReadAloudText.mark(document, ReadAloudText.locale(document))
    }

    private fun cleaned(html: String): Document {
        val opened = SVG_IMAGE.replace(html) { match -> "<img src=\"${match.groupValues[1]}\"/>" }
            .let { text ->
                SELF_CLOSED.replace(text) { match ->
                    val tag = match.groupValues[1]
                    if (tag.lowercase() in VOID) match.value else "<$tag${match.groupValues[2]}></$tag>"
                }
            }
        val document: Document = Jsoup.parse(opened)
        document.select("script, iframe, object, embed, form, audio, video, meta[http-equiv], base").remove()
        document.allElements.forEach { element ->
            element.attributes().asList().map { it.key }
                .filter { it.startsWith("on", ignoreCase = true) }
                .forEach(element::removeAttr)
        }
        document.select("a[href]").forEach { link ->
            val href = link.attr("href").trim()
            if (href.isEmpty() || href.startsWith("//") || OUTSIDE_LINK.containsMatchIn(href)) link.removeAttr("href")
        }
        return document
    }

    fun mimeType(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "css" -> "text/css"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "svg" -> "image/svg+xml"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "html", "htm", "xhtml", "xml" -> "text/html"
        else -> "application/octet-stream"
    }

    const val SCRIPT = """
window.R=(function(){
  var paged=false,page=0;
  var W=function(){return window.innerWidth;};
  var root=document.documentElement;
  function pages(){return Math.max(1,Math.round(root.scrollWidth/W()));}
  function room(){return Math.max(0,root.scrollHeight-window.innerHeight);}
  function state(edge){
    if(paged){var c=pages();return JSON.stringify({page:page,count:c,pos:c>1?page/(c-1):0,edge:edge||null});}
    var r=room();
    return JSON.stringify({page:0,count:1,pos:r>0?window.scrollY/r:0,edge:edge||null});
  }
  function jump(p){page=p;window.scrollTo({left:p*W(),top:0,behavior:'instant'});}
  // The look's page turn: the new page shows at once and comes in the look's way (Tankobon cut, Bunko spine...).
  function turn(t,d){
    var b=document.body,o=(page*W()+W()/2)+'px 50%',e='cubic-bezier(.2,.8,.2,1)',k,ms=380;
    var from=d>0?1:-1;
    // The clip turns use a cover in the page's colour fixed to the screen, with a hole that grows: clipping the
    // body itself fails past the first page, as its columns overflow it.
    function cover(inner,ms2,e2){
      var c=document.createElement('div');
      c.style.cssText='position:fixed;left:0;top:0;width:100vw;height:100vh;pointer-events:none;z-index:2147483647;background:'+getComputedStyle(b).backgroundColor;
      root.appendChild(c);
      var rect='0 0,100% 0,100% 100%,0 100%,0 0,';
      var a=c.animate(inner.map(function(h){return {clipPath:'polygon(evenodd,'+rect+h+')'};}),{duration:ms2,easing:e2,fill:'forwards'});
      a.onfinish=a.oncancel=function(){c.remove();};
    }
    switch(t){
      case 'tk':cover(d>0?['100% 100%,100% 100%,100% 100%','100% 100%,-150% 100%,100% -150%']:['0 0,0 0,0 0','0 0,250% 0,0 250%'],380,'cubic-bezier(.7,0,.2,1)');return;
      case 'md':k=[{transform:'translateX('+(from*30)+'px) scale(.97)',opacity:0},{transform:'none',opacity:1}];break;
      case 'gg':k=[{transform:'perspective(900px) rotateX(-60deg)',transformOrigin:(page*W()+W()/2)+'px 0',opacity:.4},{transform:'none',transformOrigin:(page*W()+W()/2)+'px 0',opacity:1}];ms=450;break;
      case 'bk':k=[{transform:'perspective(1200px) rotateY('+(from*-70)+'deg)',transformOrigin:(page*W()+(d>0?0:W()))+'px 50%',filter:'brightness(.7)'},{transform:'none',transformOrigin:(page*W()+(d>0?0:W()))+'px 50%',filter:'none'}];ms=600;break;
      case 'sy':k=[{transform:'scaleY(.03)',transformOrigin:o,filter:'brightness(3)'},{transform:'scaleY(1.04)',transformOrigin:o,filter:'brightness(1.4)',offset:.6},{transform:'none',transformOrigin:o,filter:'none'}];ms=320;e='ease-out';break;
      case 'rp':cover(['0 50%,100% 50%,100% 50%,0 50%','0 0,100% 0,100% 100%,0 100%'],300,'steps(5,end)');return;
      case 'ek':k=[{transform:'perspective(900px) rotateX(85deg)',transformOrigin:(page*W()+W()/2)+'px 0'},{transform:'none',transformOrigin:(page*W()+W()/2)+'px 0'}];e='cubic-bezier(.3,1.4,.6,1)';break;
      case 'kb':cover(['0 0,100% 0,100% 0,0 0','0 0,100% 0,100% 100%,0 100%'],420,'steps(6,end)');return;
      case 'st':k=[{transform:'rotate('+(from*4)+'deg) scale(1.04)',transformOrigin:o,opacity:0},{transform:'none',transformOrigin:o,opacity:1}];ms=420;break;
      case 'gl':k=[{filter:'blur(10px)',opacity:.3},{filter:'none',opacity:1}];ms=420;break;
      default:return;
    }
    if(b.animate)b.animate(k,{duration:ms,easing:e});
  }
  return {
    init:function(isPaged,pos){
      paged=isPaged;
      if(paged){jump(Math.round(pos*(pages()-1)));}
      else{window.scrollTo({top:pos*room(),left:0,behavior:'instant'});}
      return state();
    },
    move:function(d,t){
      if(paged){
        var c=pages(),n=page+d;
        if(n<0)return state('start');
        if(n>=c)return state('end');
        if(t){jump(n);turn(t,d);return state();}
        page=n;
        window.scrollTo({left:n*W(),top:0,behavior:'smooth'});
        return state();
      }
      var r=room(),y=window.scrollY;
      if(d>0&&y>=r-2)return state('end');
      if(d<0&&y<=2)return state('start');
      window.scrollBy({top:d*window.innerHeight*0.9,behavior:'smooth'});
      return state();
    },
    state:function(){return state();},
    linkAt:function(x,y){
      var e=document.elementFromPoint(x,y);
      var a=e&&e.closest?e.closest('a[href]'):null;
      return a?a.getAttribute('href'):'';
    },
    anchor:function(id){
      var e=document.getElementById(id)||document.getElementsByName(id)[0];
      if(!e)return state();
      if(paged){
        var p=Math.floor((e.getBoundingClientRect().left+window.scrollX)/W());
        jump(Math.max(0,Math.min(p,pages()-1)));
      }else{e.scrollIntoView({behavior:'instant'});}
      return state();
    },
    say:function(i){
      var old=document.querySelectorAll('.aniliphy-say');
      for(var k=0;k<old.length;k++)old[k].classList.remove('aniliphy-say');
      var els=document.querySelectorAll('[data-s="'+i+'"]');
      if(!els.length)return state();
      for(var k=0;k<els.length;k++)els[k].classList.add('aniliphy-say');
      var r=els[0].getBoundingClientRect();
      if(paged){
        var p=Math.max(0,Math.min(Math.floor((r.left+window.scrollX+1)/W()),pages()-1));
        if(p!==page){page=p;window.scrollTo({left:p*W(),top:0,behavior:'smooth'});}
      }else{
        var h=window.innerHeight;
        if(r.top<h*0.08||r.bottom>h*0.8)window.scrollTo({top:Math.max(0,window.scrollY+r.top-h*0.25),left:0,behavior:'instant'});
      }
      return state();
    },
    hush:function(){
      var old=document.querySelectorAll('.aniliphy-say');
      for(var k=0;k<old.length;k++)old[k].classList.remove('aniliphy-say');
      return '';
    },
    firstOnPage:function(){
      var els=document.querySelectorAll('[data-s]');
      for(var k=0;k<els.length;k++){
        var r=els[k].getBoundingClientRect();
        if(r.width===0&&r.height===0)continue;
        if(paged?r.right>1:r.bottom>1)return +els[k].getAttribute('data-s');
      }
      return els.length?+els[els.length-1].getAttribute('data-s'):0;
    },
    sentenceAt:function(x,y){
      var e=document.elementFromPoint(x,y);
      var s=e&&e.closest?e.closest('[data-s]'):null;
      return s?+s.getAttribute('data-s'):-1;
    },
    atEnd:function(d){
      if(paged)return false;
      var r=room(),y=window.scrollY;
      return d>0?y>=r-2:y<=2;
    }
  };
})();
"""
}
