package ai.walnut.lab;
import ai.walnut.owvr.FullRing;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import androidx.activity.ComponentActivity;
import androidx.activity.result.contract.ActivityResultContracts;
import org.json.*;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends ComponentActivity {
    private FullRing ring;
    private WebView view;
    private int exportId;
    private String report;
    private final androidx.activity.result.ActivityResultLauncher<String> save =
        registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
            if (uri == null || report == null) { reply(exportId,"cancelled",null); return; }
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                out.write(report.getBytes(StandardCharsets.UTF_8));
                reply(exportId,null,"true");
            } catch (Exception e) { reply(exportId,"save",null); }
            finally { report=null; }
        });

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        view=new WebView(this);
        view.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        setContentView(view);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setBlockNetworkLoads(true);
        view.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
        });
        view.addJavascriptInterface(new Object(){
            @JavascriptInterface public void postMessage(String s){runOnUiThread(()->handle(s));}
        },"OpenWalnutVoiceRing");
        ring=new FullRing(this,"lab",this::send,(error,json)->{
            if(error!=null){view.loadData("SDK initialization failed","text/html","UTF-8");return;}
            try(java.io.InputStream in=getAssets().open("lab.html");java.util.Scanner reader=new java.util.Scanner(in,"UTF-8")){
                view.loadDataWithBaseURL(null,reader.useDelimiter("\\A").next(),"text/html","UTF-8",null);
            }catch(Exception e){throw new IllegalStateException(e);}
        });
    }
    private void handle(String s){
        try{
            JSONObject m=new JSONObject(s);
            int id=m.getInt("id");
            String op=m.getString("op");
            JSONObject args=m.getJSONObject("args");
            if (op.equals("demoLanguage")) {
                android.content.SharedPreferences prefs = getPreferences(MODE_PRIVATE);
                String language = args.optString("language");
                if ("en".equals(language) || "zh".equals(language)) {
                    prefs.edit().putString("language", language).apply();
                }
                reply(id, null, JSONObject.quote(prefs.getString("language", "en")));
            } else if(op.equals("export")){
                report=args.getString("report");exportId=id;
                save.launch("OpenWalnutVoiceRing-Android-"+System.currentTimeMillis()+".json");
            }else ring.call(op,args.toString(),(error,json)->reply(id,error,json));
        }catch(JSONException ignored){}
    }
    private void reply(int id,String error,String json){
        send("{\"id\":"+id+",\"error\":"+(error!=null)+",\"value\":"+json+"}");
    }
    private void send(String json){
        if(!isDestroyed())view.evaluateJavascript("window.receive && window.receive(JSON.parse("+JSONObject.quote(json)+"))",null);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){return (ring!=null&&ring.handleKey(e))||super.dispatchKeyEvent(e);}
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] result){
        super.onRequestPermissionsResult(code,names,result);
        if(ring!=null)ring.permissions(code,names,result);
    }
    @Override protected void onDestroy(){super.onDestroy();view.destroy();}
}
