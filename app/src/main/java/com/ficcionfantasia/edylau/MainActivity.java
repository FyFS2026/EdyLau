package com.ficcionfantasia.edylau;
import android.app.Activity;import android.content.*;import android.database.Cursor;import android.net.Uri;import android.os.*;import android.provider.*;import android.provider.DocumentsContract.Document;import android.util.Base64;import android.view.WindowManager;import android.webkit.*;
import org.json.*;import java.io.*;import java.util.*;
public class MainActivity extends Activity{
 private android.view.View fullVideo; private WebChromeClient.CustomViewCallback fullCallback; private int previousOrientation; private boolean mediaPicking=false; private String folderMime="audio/"; private WebView web;private ValueCallback<Uri[]> pick;private static final String HOST="edylau.local";
 protected void onCreate(Bundle b){super.onCreate(b);web=new WebView(this);web.setBackgroundColor(0xff060819);setContentView(web);immersive();
  WebSettings s=web.getSettings();s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setMediaPlaybackRequiresUserGesture(false);
  web.addJavascriptInterface(this,"Native");
  web.setWebViewClient(new WebViewClient(){
   public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){Uri u=r.getUrl();if(!HOST.equals(u.getHost())||!"https".equals(u.getScheme()))return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",new HashMap<>(),new ByteArrayInputStream(new byte[0]));
    if(u.getPath().startsWith("/media/"))return mediaResponse(u,r);
    try{String p=u.getPath().substring(1);return new WebResourceResponse(p.endsWith(".png")?"image/png":p.endsWith(".js")?"application/javascript":"text/html","UTF-8",getAssets().open(p));}catch(IOException e){return null;}}
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !HOST.equals(r.getUrl().getHost())||!"https".equals(r.getUrl().getScheme());}});
  web.setWebChromeClient(new WebChromeClient(){
   @Override public void onShowCustomView(android.view.View view, CustomViewCallback callback){
    if(fullVideo!=null){callback.onCustomViewHidden();return;}
    previousOrientation=getRequestedOrientation();fullVideo=view;fullCallback=callback;
    web.setVisibility(android.view.View.GONE);
    addContentView(view,new android.view.ViewGroup.LayoutParams(-1,-1));
    setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);immersive();
   }
   @Override public void onHideCustomView(){exitVideoFullscreen();}
   public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
    if(pick!=null)pick.onReceiveValue(null);pick=cb;String a=String.join(",",p.getAcceptTypes());
    folderMime=a.contains("video")?"video/":"audio/"; if(a.isEmpty()||p.getMode()==2){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE),2);return true;}
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(a.contains("video")?"video/*":a.startsWith("image")?"image/*":(a.contains(".srt")||a.contains(".vtt")||a.contains("text/"))?"*/*":"audio/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
    startActivityForResult(i,1);return true;}});
  if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},3);
  PlayService.activity = this;
  web.loadUrl("https://"+HOST+"/index.html");}
 protected void onActivityResult(int req,int res,Intent d){
  if(req==10||req==11){mediaPicking=false;if(res!=RESULT_OK||d==null)return;final String kind=folderMime;new Thread(()->{JSONArray result=new JSONArray();try{List<Uri> items=new ArrayList<>();if(req==11){Uri tree=d.getData();keepAccess(tree);scan(tree,DocumentsContract.getTreeDocumentId(tree),items,kind);}else{ClipData clips=d.getClipData();if(clips==null)items.add(d.getData());else for(int j=0;j<clips.getItemCount();j++)items.add(clips.getItemAt(j).getUri());}for(Uri u:items){try{if(req==10)keepAccess(u);JSONObject item=new JSONObject();String name=null;long size=-1;try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()){name=c.getString(0);size=c.isNull(1)?-1:c.getLong(1);}}if(name==null||size<0)continue;String type=getContentResolver().getType(u);String token=Base64.encodeToString(u.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8),Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);item.put("name",name).put("size",size).put("type",type==null?kind+"unknown":type).put("lastModified",0).put("nativeUrl","https://"+HOST+"/media/"+token);result.put(item);}catch(Exception ignored){}}}catch(Exception ignored){}runOnUiThread(()->web.evaluateJavascript("window.receiveNativeMedia("+JSONObject.quote(kind)+","+result.toString()+")",null));}).start();return;}
  if(req!=1&&req!=2){super.onActivityResult(req,res,d);return;}
  final ValueCallback<Uri[]> cb=pick;pick=null;if(cb==null)return;
  if(res!=RESULT_OK||d==null){cb.onReceiveValue(null);return;}
  if(req==2){final Uri tree=d.getData();new Thread(()->{List<Uri> out=new ArrayList<>();
    try{scan(tree,DocumentsContract.getTreeDocumentId(tree),out,folderMime);}catch(Exception e){}
    runOnUiThread(()->cb.onReceiveValue(out.toArray(new Uri[0])));}).start();return;}
  ClipData c=d.getClipData();
  if(c==null){cb.onReceiveValue(new Uri[]{d.getData()});return;}
  Uri[] u=new Uri[c.getItemCount()];for(int i=0;i<u.length;i++)u[i]=c.getItemAt(i).getUri();cb.onReceiveValue(u);}
 @JavascriptInterface public void pickMedia(String kind,boolean folder){runOnUiThread(()->{if(mediaPicking)return;mediaPicking=true;folderMime="video".equals(kind)?"video/":"audio/";Intent i=folder?new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE):new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(folderMime+"*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,folder?11:10);}catch(Exception e){mediaPicking=false;}});}
 private WebResourceResponse mediaResponse(Uri url,WebResourceRequest request){try{Uri u=Uri.parse(new String(Base64.decode(url.getLastPathSegment(),Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING),java.nio.charset.StandardCharsets.UTF_8));if(!"content".equals(u.getScheme()))throw new IOException();long size=-1;try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))size=c.getLong(0);}if(size<0)throw new IOException();String type=getContentResolver().getType(u);if(type==null)type="application/octet-stream";long start=0,end=size-1;String range=null;for(Map.Entry<String,String> e:request.getRequestHeaders().entrySet())if(e.getKey().equalsIgnoreCase("Range"))range=e.getValue();boolean partial=range!=null;if(partial){if(!range.matches("bytes=([0-9]+-[0-9]*|-[0-9]+)"))throw new IOException();String[] r=range.substring(6).split("-",-1);if(r[0].isEmpty())start=Math.max(0,size-Long.parseLong(r[1]));else{start=Long.parseLong(r[0]);if(!r[1].isEmpty())end=Math.min(end,Long.parseLong(r[1]));}}if(start>=size||end<start){Map<String,String> h=new HashMap<>();h.put("Content-Range","bytes */"+size);return new WebResourceResponse(type,null,416,"Range Not Satisfiable",h,new ByteArrayInputStream(new byte[0]));}InputStream in=getContentResolver().openInputStream(u);if(in==null)throw new IOException();try{long left=start;while(left>0){long n=in.skip(left);if(n<=0){if(in.read()<0)throw new EOFException();n=1;}left-=n;}}catch(Exception e){in.close();throw e;}final long length=end-start+1;InputStream bounded=new FilterInputStream(in){long remaining=length;public int read()throws IOException{if(remaining<=0)return -1;int b=super.read();if(b>=0)remaining--;return b;}public int read(byte[] b,int off,int len)throws IOException{if(len==0)return 0;if(remaining<=0)return -1;int n=super.read(b,off,(int)Math.min(len,remaining));if(n>0)remaining-=n;return n;}};Map<String,String> h=new HashMap<>();h.put("Accept-Ranges","bytes");h.put("Content-Length",Long.toString(length));if(partial)h.put("Content-Range","bytes "+start+"-"+end+"/"+size);return new WebResourceResponse(type,null,partial?206:200,partial?"Partial Content":"OK",h,bounded);}catch(Exception e){return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",new HashMap<>(),new ByteArrayInputStream(new byte[0]));}}
 private void scan(Uri tree,String id,List<Uri> out,String kind){
  Uri kids=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
  try(Cursor c=getContentResolver().query(kids,new String[]{Document.COLUMN_DOCUMENT_ID,Document.COLUMN_MIME_TYPE},null,null,null)){
   while(c!=null&&c.moveToNext()){String k=c.getString(0),m=c.getString(1);
    if(Document.MIME_TYPE_DIR.equals(m))scan(tree,k,out,kind);else if(m!=null&&m.startsWith(kind))out.add(DocumentsContract.buildDocumentUriUsingTree(tree,k));}}}
 private void keepAccess(Uri u){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(SecurityException e){getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}}
 @JavascriptInterface public void deleteMedia(String url){new Thread(()->{boolean ok=false;try{String token=Uri.parse(url).getLastPathSegment();Uri u=Uri.parse(new String(Base64.decode(token,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING),java.nio.charset.StandardCharsets.UTF_8));ok=DocumentsContract.deleteDocument(getContentResolver(),u);}catch(Exception e){android.util.Log.w("EdyLau","Delete failed",e);}final boolean done=ok;runOnUiThread(()->web.evaluateJavascript("window.nativeDeleteResult("+JSONObject.quote(url)+","+done+")",null));}).start();}
 @JavascriptInterface public void keepOn(boolean on){runOnUiThread(()->{if(on)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);});}
 @JavascriptInterface public void share(String name,String type,String data){
  try{ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(MediaStore.MediaColumns.MIME_TYPE,type);
   Uri u=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
   try(OutputStream o=getContentResolver().openOutputStream(u)){o.write(Base64.decode(data,Base64.DEFAULT));}
   Intent i=new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   i.setClipData(ClipData.newRawUri("",u));
   runOnUiThread(()->startActivity(Intent.createChooser(i,"Compartir")));
  }catch(Exception e){runOnUiThread(()->android.widget.Toast.makeText(this,"No se pudo compartir",1).show());}}
 private void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);if(Build.VERSION.SDK_INT>=30){android.view.WindowInsetsController c=getWindow().getInsetsController();if(c!=null){c.hide(android.view.WindowInsets.Type.systemBars());c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);}}}
 @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus)immersive();}
 private void exitVideoFullscreen(){if(fullVideo==null)return;android.view.View view=fullVideo;fullVideo=null;android.view.ViewParent parent=view.getParent();if(parent instanceof android.view.ViewGroup)((android.view.ViewGroup)parent).removeView(view);web.setVisibility(android.view.View.VISIBLE);setRequestedOrientation(previousOrientation);WebChromeClient.CustomViewCallback cb=fullCallback;fullCallback=null;if(cb!=null)cb.onCustomViewHidden();immersive();}
 public void onBackPressed(){if(fullVideo!=null){exitVideoFullscreen();return;}moveTaskToBack(true);}
 @JavascriptInterface public void playbackState(String title, boolean playing, long position, long duration){runOnUiThread(()->{Intent i=new Intent(this,PlayService.class).putExtra("title",title).putExtra("playing",playing).putExtra("position",position).putExtra("duration",duration);try{if(playing){if(PlayService.running)startService(i);else startForegroundService(i);}else if(PlayService.running)startService(i);}catch(IllegalStateException|SecurityException e){android.util.Log.w("EdyLau","Media service unavailable",e);}});}
 void mediaCommand(String command,long position){runOnUiThread(()->web.evaluateJavascript("window.nativeMediaCommand("+JSONObject.quote(command)+","+position+")",null));}
 protected void onDestroy(){PlayService.activity=null;stopService(new Intent(this,PlayService.class));web.destroy();super.onDestroy();}
}
