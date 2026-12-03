package org.modafox.browser.browser.reader

import android.content.Context
import android.text.TextUtils
import org.json.JSONObject
import org.modafox.browser.R
import java.text.DateFormat
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Date
import java.util.UUID

data class ReaderArticle(
    val pageUrl: String,
    val title: String,
    val byline: String,
    val siteName: String,
    val publishedTime: String,
    val lang: String,
    val dir: String,
    val minutes: Int,
    val content: String
) {
    companion object {
        fun parse(pageUrl: String, raw: String?): ReaderArticle? {
            val json = runCatching { JSONObject(raw ?: return null) }.getOrNull() ?: return null
            val content = json.optString("content").takeIf { it.isNotBlank() } ?: return null
            return ReaderArticle(
                pageUrl = pageUrl,
                title = json.optString("title").trim(),
                byline = json.optString("byline").trim(),
                siteName = json.optString("siteName").trim(),
                publishedTime = json.optString("publishedTime").trim(),
                lang = json.optString("lang").trim(),
                dir = json.optString("dir").trim().lowercase().takeIf { it == "rtl" || it == "ltr" }.orEmpty(),
                minutes = json.optInt("minutes", 0),
                content = content
            )
        }
    }
}

private fun formatPublished(raw: String): String {
    if (raw.isBlank()) return ""
    val date = runCatching { Date.from(OffsetDateTime.parse(raw).toInstant()) }.getOrNull()
        ?: runCatching { Date.from(LocalDate.parse(raw.take(10)).atStartOfDay(ZoneId.systemDefault()).toInstant()) }.getOrNull()
        ?: return ""
    return DateFormat.getDateInstance(DateFormat.MEDIUM).format(date)
}

internal fun ReaderArticle.toHtml(context: Context, settings: ReaderSettings, appTheme: String): String {
    val nonce = UUID.randomUUID().toString().replace("-", "")
    val host = runCatching { java.net.URL(pageUrl).host.removePrefix("www.") }.getOrDefault("")
    val site = TextUtils.htmlEncode(siteName.ifBlank { host })
    val meta = listOfNotNull(
        byline.takeIf { it.isNotBlank() && it != siteName },
        formatPublished(publishedTime).takeIf { it.isNotBlank() },
        minutes.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.reader_minutes_read, it, it) }
    ).joinToString(" · ") { TextUtils.htmlEncode(it) }
    val langAttr = if (lang.isNotBlank()) " lang=\"${TextUtils.htmlEncode(lang)}\"" else ""
    val dirAttr = if (dir.isNotBlank()) " dir=\"$dir\"" else ""
    val s = settings.resolved(appTheme)
    return """<!DOCTYPE html>
<html$langAttr$dirAttr data-theme="${s.theme}" data-font="${s.font}" data-lh="${s.lineSpacing}" data-width="${s.width}" style="--fs:${s.fontSize}px">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src * data: blob:; script-src 'nonce-$nonce'; object-src 'none'; style-src 'unsafe-inline'">
<style>
html{--bg:#ffffff;--fg:#1a1a1a;--muted:#5f6368;--link:#1a73e8;--rule:#dadce0;--code:#f1f3f4;--lh:1.7;--maxw:40em;--pad:20px;--fs:18px;-webkit-text-size-adjust:100%;}
html[data-theme=sepia]{--bg:#f4ecd8;--fg:#5b4636;--muted:#8a7560;--link:#9a5b1e;--rule:#dccfb4;--code:#ebe0c8;}
html[data-theme=dark]{--bg:#121212;--fg:#e3e3e3;--muted:#a0a0a0;--link:#8ab4f8;--rule:#3a3a3a;--code:#1e1e1e;}
html[data-lh=compact]{--lh:1.45;}
html[data-lh=relaxed]{--lh:2;}
html[data-width=narrow]{--maxw:34em;--pad:32px;}
html[data-width=wide]{--maxw:none;--pad:12px;}
html,body{background:var(--bg);color:var(--fg);}
body{margin:0 auto;max-width:var(--maxw);padding:20px var(--pad) 48px;font-size:var(--fs);line-height:var(--lh);font-family:Georgia,'Noto Serif',serif;overflow-wrap:break-word;transition:background-color .2s,color .2s;}
html[data-font=sans] body{font-family:-apple-system,Roboto,'Noto Sans',sans-serif;}
.mf-site{font:600 .72em/1.4 -apple-system,Roboto,sans-serif;letter-spacing:.06em;text-transform:uppercase;color:var(--muted);margin:0 0 8px;}
.mf-title{font:700 1.55em/1.25 -apple-system,Roboto,sans-serif;margin:0 0 10px;}
.mf-meta{font:400 .8em/1.5 -apple-system,Roboto,sans-serif;color:var(--muted);margin:0 0 20px;padding-bottom:16px;border-bottom:1px solid var(--rule);}
h1,h2,h3,h4,h5,h6{font-family:-apple-system,Roboto,sans-serif;line-height:1.3;}
a{color:var(--link);}
img,video,iframe{max-width:100%;height:auto;}
img{display:block;margin:16px auto;border-radius:6px;}
pre,code{background:var(--code);border-radius:4px;font-size:.85em;}
pre{padding:12px;overflow-x:auto;}
code{padding:1px 4px;}
pre code{padding:0;}
blockquote{border-inline-start:3px solid var(--rule);margin:16px 0;padding:2px 16px;color:var(--muted);}
figure{margin:16px 0;}
figcaption{font-size:.75em;color:var(--muted);text-align:center;margin-top:4px;}
table{border-collapse:collapse;display:block;overflow-x:auto;max-width:100%;}
td,th{border:1px solid var(--rule);padding:6px 8px;}
hr{border:0;border-top:1px solid var(--rule);}
</style>
<script nonce="$nonce">
(function(){
  var d=document.documentElement;
  var baseUrl=${JSONObject.quote(pageUrl.substringBefore('#'))};
  var allowed={font:1,theme:1,lh:1,width:1};
  function apply(){
    var h=location.hash.slice(1);
    if(!h||h.indexOf('=')===-1)return;
    var y=window.scrollY,max=Math.max(1,d.scrollHeight-innerHeight),ratio=y/max;
    h.split('&').forEach(function(p){
      var kv=p.split('=');if(kv.length!==2)return;
      var k=kv[0],v=decodeURIComponent(kv[1]);
      if(k==='fs')d.style.setProperty('--fs',v+'px');
      else if(allowed[k])d.setAttribute('data-'+k,v);
    });
    if(y>0)scrollTo(0,ratio*Math.max(1,d.scrollHeight-innerHeight));
  }
  apply();
  addEventListener('hashchange',apply);
  addEventListener('DOMContentLoaded',function(){
    var t=document.querySelector('.mf-title'),h1=document.querySelector('article h1');
    if(t&&h1&&t.textContent.trim().toLowerCase()===h1.textContent.trim().toLowerCase())h1.remove();
    document.querySelectorAll('article a[target]').forEach(function(a){a.removeAttribute('target');});
    document.addEventListener('click',function(e){
      var a=e.target&&e.target.closest?e.target.closest('article a[href]'):null;
      if(!a)return;
      var href=a.getAttribute('href')||'';
      var hashIdx=href.indexOf('#');
      if(hashIdx!==-1){
        var before=href.slice(0,hashIdx),id=href.slice(hashIdx+1);
        if((!before||before===baseUrl)&&id){
          var el=document.getElementById(id)||document.getElementsByName(id)[0];
          if(el){e.preventDefault();el.scrollIntoView({behavior:'smooth'});}
        }
      }
    });
  });
})();
</script>
</head>
<body>
<header>
${if (site.isNotBlank()) "<p class=\"mf-site\">$site</p>" else ""}
${if (title.isNotBlank()) "<h1 class=\"mf-title\">${TextUtils.htmlEncode(title)}</h1>" else ""}
${if (meta.isNotBlank()) "<p class=\"mf-meta\">$meta</p>" else ""}
</header>
<article>$content</article>
</body>
</html>"""
}
