package com.ficcionfantasia.edylau;
import android.app.Activity;import android.content.*;import android.database.Cursor;import android.net.Uri;import android.os.*;import android.provider.*;import android.provider.DocumentsContract.Document;import android.util.Base64;import android.view.WindowManager;import android.webkit.*;
import java.io.*;import java.util.*;
public class MainActivity extends Activity{
 private WebView web;private ValueCallback<Uri[]> pick;private static final String HOST="edylau.local";
 protected void onCreate(Bundle b){super.onCreate(b);web=new WebView(this);web.setBackgroundColor(0xff060819);setContentView(web);
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setMediaPlaybackRequiresUserGesture(false);
  web.addJavascriptInterface(this,"Native");
  web.setWebViewClient(new WebViewClient(){
   public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){Uri u=r.getUrl();if(!HOST.equals(u.getHost()))return null;
    try{String p=u.getPath().substring(1);return new WebResourceResponse(p.endsWith(".png")?"image/png":"text/html","UTF-8",getAssets().open(p));}catch(IOException e){return null;}}
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !HOST.equals(r.getUrl().getHost());}});
  web.setWebChromeClient(new WebChromeClient(){
   public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
    if(pick!=null)pick.onReceiveValue(null);pick=cb;String a=String.join(",",p.getAcceptTypes());
    if(a.isEmpty()){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE),2);return true;}
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(a.startsWith("image")?"image/*":"audio/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
    startActivityForResult(i,1);return true;}});
  if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},3);
  startForegroundService(new Intent(this,PlayService.class));
  web.loadUrl("https://"+HOST+"/index.html");}
 protected void onActivityResult(int req,int res,Intent d){
  final ValueCallback<Uri[]> cb=pick;pick=null;if(cb==null)return;
  if(res!=RESULT_OK||d==null){cb.onReceiveValue(null);return;}
  if(req==2){final Uri tree=d.getData();new Thread(()->{List<Uri> out=new ArrayList<>();
    try{scan(tree,DocumentsContract.getTreeDocumentId(tree),out);}catch(Exception e){}
    runOnUiThread(()->cb.onReceiveValue(out.toArray(new Uri[0])));}).start();return;}
  ClipData c=d.getClipData();
  if(c==null){cb.onReceiveValue(new Uri[]{d.getData()});return;}
  Uri[] u=new Uri[c.getItemCount()];for(int i=0;i<u.length;i++)u[i]=c.getItemAt(i).getUri();cb.onReceiveValue(u);}
 private void scan(Uri tree,String id,List<Uri> out){
  Uri kids=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
  try(Cursor c=getContentResolver().query(kids,new String[]{Document.COLUMN_DOCUMENT_ID,Document.COLUMN_MIME_TYPE},null,null,null)){
   while(c!=null&&c.moveToNext()){String k=c.getString(0),m=c.getString(1);
    if(Document.MIME_TYPE_DIR.equals(m))scan(tree,k,out);else if(m!=null&&m.startsWith("audio/"))out.add(DocumentsContract.buildDocumentUriUsingTree(tree,k));}}}
 @JavascriptInterface public void keepOn(boolean on){runOnUiThread(()->{if(on)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);});}
 @JavascriptInterface public void share(String name,String type,String data){
  try{ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(MediaStore.MediaColumns.MIME_TYPE,type);
   Uri u=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
   try(OutputStream o=getContentResolver().openOutputStream(u)){o.write(Base64.decode(data,Base64.DEFAULT));}
   Intent i=new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   i.setClipData(ClipData.newRawUri("",u));
   runOnUiThread(()->startActivity(Intent.createChooser(i,"Compartir")));
  }catch(Exception e){runOnUiThread(()->android.widget.Toast.makeText(this,"No se pudo compartir",1).show());}}
 public void onBackPressed(){moveTaskToBack(true);}
 protected void onDestroy(){stopService(new Intent(this,PlayService.class));web.destroy();super.onDestroy();}
}
