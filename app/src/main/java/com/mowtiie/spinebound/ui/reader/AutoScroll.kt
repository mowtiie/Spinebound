package com.mowtiie.spinebound.ui.reader

// Scrolls the page from inside it, a frame at a time. Readium only says where the page is once it has been still
// for a tenth of a second, so it rests that long every few seconds. Each call keeps it going for a little longer,
// so it stops by itself if the calls do.
internal object AutoScroll {
    private const val REST_EVERY_MILLIS = 5_000
    private const val REST_MILLIS = 150
    private const val LEASE_MILLIS = 1_500

    // Starts or carries on, and answers with the window's height and whether the end of the file is showing.
    fun script(dpPerSecond: Int): String = """(function(){
        var s=window.spineboundScroll;
        if(!s){
            s=window.spineboundScroll={y:null,last:null,run:false};
            s.step=function(t){
                if(performance.now()>s.until){s.run=false;return;}
                var e=document.scrollingElement;
                if(s.y===null||Math.abs(e.scrollTop-s.y)>2)s.y=e.scrollTop;
                if(s.last!==null&&t%$REST_EVERY_MILLIS>$REST_MILLIS){
                    s.y=Math.min(s.y+s.speed*Math.min(t-s.last,100)/1000,e.scrollHeight-window.innerHeight);
                    window.scrollTo(window.scrollX,s.y);
                }
                s.last=t;
                requestAnimationFrame(s.step);
            };
        }
        s.speed=$dpPerSecond;
        s.until=performance.now()+$LEASE_MILLIS;
        if(!s.run){s.run=true;s.y=null;s.last=null;requestAnimationFrame(s.step);}
        var e=document.scrollingElement;
        return window.innerHeight+' '+(e.scrollTop+window.innerHeight>=e.scrollHeight-2);
    })()"""

    const val STOP_SCRIPT = "if(window.spineboundScroll)window.spineboundScroll.until=0;"

    data class State(val viewportHeight: Int, val isAtEnd: Boolean)

    fun parse(answer: String?): State? {
        val parts = answer?.trim('"')?.split(' ') ?: return null
        val height = parts.firstOrNull()?.toIntOrNull() ?: return null
        return State(height, parts.getOrNull(1) == "true")
    }
}
