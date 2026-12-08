package dev.prism.lockstudio;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Locale;

/** Build-specific SystemUI allowlist. Only date/weather and known control labels are read. */
final class ControlSkinReader {
    private static final String PREFIX="com.android.systemui:id/";
    // matches visit order so most children come from one binder call
    static final int PREFETCH=AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_DEPTH_FIRST;
    interface Node {
        String getViewIdResourceName(); boolean isVisibleToUser(); void getBoundsInScreen(Rect r);
        boolean isLongClickable(); CharSequence getClassName(); CharSequence getText(); CharSequence getContentDescription();
        int getChildCount(); Node getChild(int i);
    }
    private static final class AndroidNode implements Node {
        private final AccessibilityNodeInfo n;
        AndroidNode(AccessibilityNodeInfo n){this.n=n;}
        public String getViewIdResourceName(){return n.getViewIdResourceName();}
        public boolean isVisibleToUser(){return n.isVisibleToUser();}
        public void getBoundsInScreen(Rect r){n.getBoundsInScreen(r);}
        public boolean isLongClickable(){return n.isLongClickable();}
        public CharSequence getClassName(){return n.getClassName();}
        public CharSequence getText(){return n.getText();}
        public CharSequence getContentDescription(){return n.getContentDescription();}
        public int getChildCount(){return n.getChildCount();}
        public Node getChild(int i){AccessibilityNodeInfo child=n.getChild(i,PREFETCH);return child==null?null:new AndroidNode(child);}
    }
    static ControlSkinState read(AccessibilityNodeInfo root,int width,int height) {return read(new AndroidNode(root),width,height);}
    static ControlSkinState read(Node root,int width,int height) {
        ControlSkinState state=new ControlSkinState();
        visit(root,state,width,height,0,false);
        return state;
    }
    private static void visit(Node node,ControlSkinState s,int w,int h,int depth,boolean inLockscreen) {
        if(depth>40 || ++s.nodes>700) {s.blocked=true;return;}
        String id=node.getViewIdResourceName();
        boolean visible=node.isVisibleToUser();
        if(visible && isBlockingId(id)) {s.blocked=true;return;}
        if("element:lockscreen".equals(id)) {inLockscreen=visible;s.lockscreen=visible;}
        Rect r=new Rect();node.getBoundsInScreen(r);
        if(inLockscreen && visible && valid(r,w,h)) {
            if((PREFIX+"date").equals(id)) addText(s,"date",node.getText(),r);
            else if((PREFIX+"weather_text_view").equals(id)) {
                String t=bounded(node.getText());
                if(t.matches("[−+\\-]?\\d{1,3}\\s*°\\s*[CFcf]?")) {
                    String condition=weatherKind(bounded(node.getContentDescription()),t);
                    s.items.add(new ControlSkinState.Item(condition.isEmpty()?"weather":"weather:"+condition,t,r));
                }
            } else if((PREFIX+"device_entry_icon_view").equals(id)) {
                String sensor="sensor";
                for(int i=0;i<node.getChildCount();i++) {
                    Node child=node.getChild(i);
                    if(child!=null && child.isVisibleToUser() && (PREFIX+"device_entry_icon_fg").equals(child.getViewIdResourceName())) {
                        String label=bounded(child.getContentDescription());
                        if("Unlocked".equals(label)){s.blocked=true;return;}
                        if("Fingerprint sensor".equals(label))sensor="fingerprint";
                    }
                }
                s.items.add(new ControlSkinState.Item(sensor,"",r));
            } else if(node.isLongClickable() && "android.widget.ImageView".contentEquals(node.getClassName()==null?"":node.getClassName())
                && r.top>h*.85f && r.width()<w*.2f && (r.right<w*.25f || r.left>w*.75f)) {
                String kind=shortcutKind(bounded(node.getContentDescription()));
                if(!kind.isEmpty())s.items.add(new ControlSkinState.Item(kind,"",r));
            }
        }
        // These branches contain no allowlisted controls. Do not traverse private notification
        // content, or let notification volume consume the bounded lock-screen scan budget.
        if((PREFIX+"notification_stack_scroller").equals(id) || (PREFIX+"shared_notification_container").equals(id))return;
        // ViewFactoryHolder reports invisible even for visible embedded Android views on this build.
        // Explicit scene/bouncer/shade markers provide the gate; do not infer ancestry visibility here.
        for(int i=0;i<node.getChildCount() && !s.blocked;i++) {Node child=node.getChild(i);if(child!=null)visit(child,s,w,h,depth+1,inLockscreen);}
    }
    static boolean isBlockingId(String id) {
        if(id==null)return false;
        String lower=id.toLowerCase(Locale.ROOT);
        return lower.contains("bouncer") || lower.equals(PREFIX+"pinEntry".toLowerCase(Locale.ROOT))
            || lower.equals(PREFIX+"pin_pad_grid") || lower.equals(PREFIX+"keyguard_password_view")
            || lower.equals(PREFIX+"keyguard_pattern_view") || lower.equals(PREFIX+"quick_settings_panel")
            || lower.equals(PREFIX+"expanded_qs_scroll_view") || lower.equals("element:shade") || lower.equals("element:quicksettings");
    }
    static String shortcutKind(String label) {
        switch(label.toLowerCase(Locale.ROOT)) {
            case "wallet": case "open wallet":return "wallet";
            case "now playing": case "search for a song": case "identify song":return "music";
            case "camera": case "open camera":return "camera";
            default:return "";
        }
    }
    static String weatherKind(String label,String temperature) {
        String condition=label.toLowerCase(Locale.ROOT);
        String suffix=", "+temperature.toLowerCase(Locale.ROOT);
        if(!condition.endsWith(suffix))return "";
        condition=condition.substring(0,condition.length()-suffix.length()).trim();
        switch(condition) {
            case "clear with periodic clouds":case "partly cloudy":case "mostly sunny":return "partly-cloudy";
            case "cloudy":case "mostly cloudy":case "overcast":return "cloudy";
            case "rain":case "light rain":case "showers":case "drizzle":return "rain";
            case "snow":case "light snow":case "flurries":return "snow";
            case "thunderstorm":case "thunderstorms":return "storm";
            case "fog":case "mist":case "haze":return "fog";
            // No inference of day/night, sunset or conditions from time/temperature alone.
            default:return "";
        }
    }
    private static void addText(ControlSkinState s,String kind,CharSequence value,Rect r) {
        String text=bounded(value);if(!text.isEmpty())s.items.add(new ControlSkinState.Item(kind,text,r));
    }
    private static String bounded(CharSequence value) {return value==null || value.length()>80?"":value.toString();}
    static boolean valid(Rect r,int w,int h) {return r.width()>0 && r.height()>0 && r.left>=0 && r.top>=0 && r.right<=w && r.bottom<=h;}
}
