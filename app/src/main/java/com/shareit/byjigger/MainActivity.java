package com.shareit.byjigger;

import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.provider.OpenableColumns;
import android.provider.MediaStore;
import android.content.ContentValues;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_FILES = 41;
    private static final int PORT = 8988;
    private static final String SERVICE_TYPE = "_shareitpromax._tcp.";
    private NsdManager nsd;
    private NsdManager.RegistrationListener registrationListener;
    private NsdManager.DiscoveryListener discoveryListener;
    private final ArrayList<NsdServiceInfo> nearby = new ArrayList<>();
    private boolean discovering = false;
    private final ArrayList<Uri> selected = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private LinearLayout root, fileList;
    private TextView status, address, progressText, countText;
    private EditText ipInput;
    private ProgressBar progress;
    private Button receiveButton, sendButton;
    private ServerSocket server;
    private volatile boolean receiving = false;
    private volatile boolean sending = false;
    private PowerManager.WakeLock wakeLock;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(7,89,199));
        getWindow().setNavigationBarColor(Color.rgb(244,247,252));
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        buildUi();
        nsd = (NsdManager)getSystemService(NSD_SERVICE);
        updateAddress();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private void buildUi() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        root = vertical(); root.setPadding(dp(20),dp(18),dp(20),dp(28)); root.setBackgroundColor(Color.rgb(244,247,252));
        scroll.addView(root); setContentView(scroll);

        LinearLayout hero = vertical(); hero.setPadding(dp(20),dp(20),dp(20),dp(20)); hero.setBackground(shape(Color.rgb(7,91,205),24));
        TextView brand = text("↗  SHAREIT PRO MAX",22,Color.WHITE,true);
        TextView tagline = text("Fast local sharing. No internet required.",13,0xFFDCEBFF,false);
        hero.addView(brand); addGap(hero,dp(7)); hero.addView(tagline); root.addView(hero);
        addGap(root,dp(20));

        TextView title = text("Share files between nearby devices",19,0xFF152238,true); root.addView(title);
        addGap(root,dp(5)); root.addView(text("Connect both phones to the same Wi-Fi network, or use a phone hotspot.",13,0xFF68758A,false));
        addGap(root,dp(18));

        LinearLayout card = vertical(); card.setPadding(dp(16),dp(16),dp(16),dp(16)); card.setBackground(shape(Color.WHITE,20));
        card.addView(text("1. SEND FILES",13,0xFF087DFF,true)); addGap(card,dp(8));
        card.addView(text("Choose photos, videos, music, documents or APK files.",14,0xFF526176,false));
        addGap(card,dp(12));
        Button choose = button("＋  Select what to share",0xFF087DFF); card.addView(choose);
        choose.setOnClickListener(v -> showShareSelector());
        countText = text("No files selected",13,0xFF68758A,false); addGap(card,dp(8)); card.addView(countText);
        fileList = vertical(); card.addView(fileList);
        addGap(card,dp(14));
        ipInput = new EditText(this); ipInput.setSingleLine(true); ipInput.setTextSize(15);
        ipInput.setHint("Receiver IP address (example: 192.168.1.8)");
        ipInput.setInputType( android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI );
        ipInput.setPadding(dp(12),dp(10),dp(12),dp(10)); ipInput.setBackground(shape(0xFFF1F5FA,12)); card.addView(ipInput);
        addGap(card,dp(8));
        Button findButton = button("⌕  Find nearby devices",0xFF1769C2); card.addView(findButton);
        findButton.setOnClickListener(v -> discoverDevices());
        addGap(card,dp(10));
        sendButton = button("Send selected files",0xFF0759C7); card.addView(sendButton);
        sendButton.setOnClickListener(v -> sendFiles());
        root.addView(card); addGap(root,dp(16));

        LinearLayout receive = vertical(); receive.setPadding(dp(16),dp(16),dp(16),dp(16)); receive.setBackground(shape(Color.WHITE,20));
        receive.addView(text("2. RECEIVE FILES",13,0xFF087DFF,true)); addGap(receive,dp(8));
        receive.addView(text("Start receiving to make this phone available on your local network.",14,0xFF526176,false));
        addGap(receive,dp(12));
        address = text("Local address: checking…",14,0xFF152238,true); receive.addView(address);
        addGap(receive,dp(10));
        receiveButton = button("Start receiving",0xFF10A66A); receive.addView(receiveButton);
        receiveButton.setOnClickListener(v -> { if(receiving) stopServer(); else startServer(); });
        addGap(receive,dp(12));
        status = text("Ready. Choose Send or Start receiving.",13,0xFF68758A,false); receive.addView(status);
        root.addView(receive); addGap(root,dp(16));

        LinearLayout transfer = vertical(); transfer.setPadding(dp(16),dp(14),dp(16),dp(14)); transfer.setBackground(shape(Color.WHITE,18));
        transfer.addView(text("TRANSFER STATUS",12,0xFF68758A,true));
        progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); progress.setMax(100); progress.setProgress(0);
        addGap(transfer,dp(10)); transfer.addView(progress);
        progressText = text("Waiting for transfer…",12,0xFF526176,false); addGap(transfer,dp(7)); transfer.addView(progressText);
        root.addView(transfer);
        addGap(root,dp(16));
        TextView foot = text("ShareIt Pro Max • Local network transfer",11,0xFF98A3B3,false); foot.setGravity(Gravity.CENTER); root.addView(foot);
    }
    private void addGap(LinearLayout l,int h) { View v=new View(this); l.addView(v,new LinearLayout.LayoutParams(1,h)); }
    private Button button(String label,int color) {
        Button b=new Button(this); b.setText(label); b.setTextColor(Color.WHITE); b.setTextSize(14); b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD); b.setBackground(shape(color,14));
        b.setPadding(dp(14),dp(7),dp(14),dp(7)); return b;
    }
    private void showShareSelector() {
        final String[] labels = {"All files", "Photos", "Videos", "Music", "Apps / APKs", "Documents"};
        final String[] types = {"*/*", "image/*", "video/*", "audio/*", "application/vnd.android.package-archive", "application/pdf"};
        new AlertDialog.Builder(this).setTitle("Choose what to share")
            .setItems(labels, (dialog, which) -> pickFiles(types[which]))
            .setNegativeButton("Cancel", null).show();
    }
    private void pickFiles(String mime) {
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType(mime);
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(i,PICK_FILES); }
        catch(Exception e) { toast("No file picker is available."); }
    }
    private void registerNearbyService() {
        if(nsd==null || registrationListener!=null)return;
        NsdServiceInfo info=new NsdServiceInfo();
        info.setServiceName("ShareIt-" + android.os.Build.MODEL.replaceAll("[^A-Za-z0-9_-]",""));
        info.setServiceType(SERVICE_TYPE); info.setPort(PORT);
        registrationListener=new NsdManager.RegistrationListener() {
            public void onServiceRegistered(NsdServiceInfo service) {}
            public void onRegistrationFailed(NsdServiceInfo service,int error) { registrationListener=null; }
            public void onServiceUnregistered(NsdServiceInfo service) {}
            public void onUnregistrationFailed(NsdServiceInfo service,int error) {}
        };
        try { nsd.registerService(info,NsdManager.PROTOCOL_DNS_SD,registrationListener); }
        catch(Exception e) { registrationListener=null; }
    }
    private void unregisterNearbyService() {
        if(nsd!=null && registrationListener!=null) {
            try { nsd.unregisterService(registrationListener); } catch(Exception ignored) {}
            registrationListener=null;
        }
    }
    private void discoverDevices() {
        if(nsd==null) { toast("Nearby discovery is unavailable."); return; }
        if(!isWifiConnected()) {
            new AlertDialog.Builder(this).setTitle("Turn on Wi-Fi")
                .setMessage("Connect both phones to the same Wi-Fi network or hotspot to find nearby devices.")
                .setPositiveButton("Wi-Fi settings",(d,w)->{
                    try { if(Build.VERSION.SDK_INT>=29) startActivity(new Intent(Settings.Panel.ACTION_WIFI)); else startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); }
                    catch(Exception e) { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); }
                }).setNegativeButton("Cancel",null).show();
            return;
        }
        nearby.clear();
        if(discovering) { toast("Already searching…"); return; }
        discoveryListener=new NsdManager.DiscoveryListener() {
            public void onDiscoveryStarted(String type) { runOnUiThread(()->status.setText("Searching for nearby ShareIt devices…")); }
            public void onServiceFound(NsdServiceInfo service) {
                if(!SERVICE_TYPE.equals(service.getServiceType()))return;
                nsd.resolveService(service,new NsdManager.ResolveListener() {
                    public void onResolveFailed(NsdServiceInfo si,int error) {}
                    public void onServiceResolved(NsdServiceInfo si) {
                        if(si.getHost()!=null) {
                            synchronized(nearby) { nearby.add(si); }
                            runOnUiThread(()->showNearbyDevices());
                        }
                    }
                });
            }
            public void onServiceLost(NsdServiceInfo service) {}
            public void onDiscoveryStopped(String type) { discovering=false; }
            public void onStartDiscoveryFailed(String type,int error) { discovering=false; runOnUiThread(()->toast("Nearby search failed. Check Wi-Fi.")); }
            public void onStopDiscoveryFailed(String type,int error) { discovering=false; }
        };
        discovering=true;
        try { nsd.discoverServices(SERVICE_TYPE,NsdManager.PROTOCOL_DNS_SD,discoveryListener); }
        catch(Exception e) { discovering=false; toast("Could not start nearby search."); }
        new Handler(Looper.getMainLooper()).postDelayed(()->{
            stopDiscovery();
            showNearbyDevices();
        },10000);
    }
    private boolean isWifiConnected() {
        try {
            android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            android.net.Network n=cm.getActiveNetwork();
            android.net.NetworkCapabilities c=cm.getNetworkCapabilities(n);
            return c!=null && c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);
        } catch(Exception e) { return localIp()!=null; }
    }
    private void stopDiscovery() {
        if(nsd!=null && discoveryListener!=null && discovering) {
            try { nsd.stopServiceDiscovery(discoveryListener); } catch(Exception ignored) {}
        }
        discovering=false; discoveryListener=null;
    }
    private void showNearbyDevices() {
        ArrayList<NsdServiceInfo> copy;
        synchronized(nearby) { copy=new ArrayList<>(nearby); }
        if(copy.isEmpty())return;
        String[] names=new String[copy.size()];
        for(int i=0;i<copy.size();i++) names[i]=copy.get(i).getServiceName()+"  •  "+copy.get(i).getHost().getHostAddress();
        new AlertDialog.Builder(this).setTitle("Nearby ShareIt devices")
            .setItems(names,(d,which)->ipInput.setText(copy.get(which).getHost().getHostAddress()))
            .setNegativeButton("Close",null).show();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode!=PICK_FILES || resultCode!=RESULT_OK || data==null) return;
        if(data.getClipData()!=null) {
            for(int n=0;n<data.getClipData().getItemCount();n++) addUri(data.getClipData().getItemAt(n).getUri());
        } else if(data.getData()!=null) addUri(data.getData());
        renderFiles();
    }
    private void addUri(Uri u) {
        if(!selected.contains(u)) {
            try { getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch(Exception ignored) {}
            selected.add(u);
        }
    }
    private String displayName(Uri uri) {
        String name="shared_file";
        try(Cursor c=getContentResolver().query(uri,null,null,null,null)) {
            if(c!=null && c.moveToFirst()) { int ix=c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if(ix>=0) name=c.getString(ix); }
        } catch(Exception ignored) {}
        if(name==null || name.trim().isEmpty()) name="shared_file";
        return name.replace("\r","_").replace("\n","_");
    }
    private long fileSize(Uri uri) {
        try(Cursor c=getContentResolver().query(uri,null,null,null,null)) {
            if(c!=null && c.moveToFirst()) { int ix=c.getColumnIndex(OpenableColumns.SIZE); if(ix>=0) return c.getLong(ix); }
        } catch(Exception ignored) {}
        return -1;
    }
    private void renderFiles() {
        fileList.removeAllViews();
        countText.setText(selected.size()+" file(s) selected");
        for(Uri u:selected) {
            TextView row=text("•  "+displayName(u)+"  ("+sizeLabel(fileSize(u))+")",12,0xFF526176,false);
            row.setPadding(0,dp(3),0,dp(3)); fileList.addView(row);
        }
    }
    private String sizeLabel(long bytes) {
        if(bytes<0)return "size unknown";
        if(bytes<1024)return bytes+" B";
        if(bytes<1048576)return new DecimalFormat("0.0").format(bytes/1024.0)+" KB";
        return new DecimalFormat("0.0").format(bytes/1048576.0)+" MB";
    }
    private void updateAddress() {
        String ip=localIp();
        address.setText("Receiver address: "+(ip==null?"Connect to Wi-Fi first":ip+":"+PORT));
    }
    private String localIp() {
        try {
            WifiManager wm=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
            int raw=wm.getConnectionInfo().getIpAddress();
            if(raw==0)return null;
            return (raw&255)+"."+((raw>>8)&255)+"."+((raw>>16)&255)+"."+((raw>>24)&255);
        } catch(Exception e) { return null; }
    }
    private void startServer() {
        if(receiving)return;
        receiving=true; receiveButton.setText("Stop receiving"); status.setText("Starting local receiver…");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try {
            PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
            wakeLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"ShareItProMax:Receive"); wakeLock.acquire(4*60*60*1000L);
        } catch(Exception ignored) {}
        new Thread(() -> {
            try {
                server=new ServerSocket(PORT,20,InetAddress.getByName("0.0.0.0"));
                registerNearbyService();
                runOnUiThread(() -> { updateAddress(); status.setText("Ready to receive. Keep this screen open."); });
                while(receiving) {
                    Socket client=server.accept();
                    new Thread(() -> handleUpload(client), "ShareIt-Upload").start();
                }
            } catch(Exception e) {
                if(receiving) runOnUiThread(() -> status.setText("Receiver error: "+e.getMessage()));
            }
        }, "ShareIt-Receiver").start();
    }
    private void stopServer() {
        receiving=false;
        try { if(server!=null)server.close(); } catch(Exception ignored) {}
        server=null; unregisterNearbyService(); stopDiscovery(); receiveButton.setText("Start receiving"); status.setText("Receiver stopped.");
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try { if(wakeLock!=null && wakeLock.isHeld())wakeLock.release(); } catch(Exception ignored) {}
    }
    private void handleUpload(Socket socket) {
        try(Socket s=socket) {
            s.setSoTimeout(120000);
            InputStream in=s.getInputStream();
            ByteArrayOutputStream header=new ByteArrayOutputStream();
            int state=0, b;
            while((b=in.read())!=-1) {
                header.write(b);
                if((state==0&&b==13)||(state==1&&b==10)||(state==2&&b==13)||(state==3&&b==10)) state++;
                else state=(b==13?1:0);
                if(state==4)break;
                if(header.size()>16384)throw new IOException("Invalid request");
            }
            String raw=header.toString("ISO-8859-1");
            String[] lines=raw.split("\r\n");
            long length=-1; String encoded="received_file";
            for(String line:lines) {
                int p=line.indexOf(':'); if(p<0)continue;
                String key=line.substring(0,p).trim().toLowerCase(Locale.US), val=line.substring(p+1).trim();
                if(key.equals("content-length"))length=Long.parseLong(val);
                if(key.equals("x-file-name"))encoded=val;
            }
            if(length<0)throw new IOException("Missing file size");
            String name=URLDecoder.decode(encoded,"UTF-8");
            name=name.replaceAll("[\\\\/:*?\"<>|]","_");
            if(name.isEmpty())name="received_file";
            ContentValues values=new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME,name);
            values.put(MediaStore.Downloads.MIME_TYPE,getContentResolver().getType(Uri.parse("content://x/"+name))==null?"application/octet-stream":"application/octet-stream");
            values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/ShareIt Pro Max");
            Uri outUri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
            if(outUri==null)throw new IOException("Cannot create destination file");
            long copied=0; byte[] buf=new byte[65536];
            try(OutputStream out=getContentResolver().openOutputStream(outUri)) {
                while(copied<length) {
                    int n=in.read(buf,0,(int)Math.min(buf.length,length-copied));
                    if(n<0)throw new EOFException("Connection ended early");
                    out.write(buf,0,n); copied+=n;
                }
            }
            s.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nOK".getBytes(StandardCharsets.US_ASCII));
            final String done=name;
            runOnUiThread(() -> { status.setText("Received: "+done); progress.setProgress(100); progressText.setText("Saved to Downloads/ShareIt Pro Max"); });
        } catch(Exception e) {
            runOnUiThread(() -> status.setText("Receive failed: "+e.getMessage()));
        }
    }
    private void sendFiles() {
        if(sending)return;
        if(selected.isEmpty()){ toast("Choose files first."); return; }
        String host=ipInput.getText().toString().trim();
        if(host.isEmpty()){ toast("Enter the receiver IP address shown on the other phone."); return; }
        if(host.contains(":"))host=host.substring(0,host.indexOf(':'));
        final String target=host;
        sending=true; sendButton.setEnabled(false); progress.setProgress(0); progressText.setText("Connecting to "+target+"…");
        executor.execute(() -> {
            int done=0;
            try {
                for(Uri uri:new ArrayList<>(selected)) {
                    String name=displayName(uri); long size=fileSize(uri);
                    if(size<0)throw new IOException("Could not read file size for "+name);
                    final String current=name; final int index=done;
                    runOnUiThread(() -> progressText.setText("Sending "+(index+1)+"/"+selected.size()+": "+current));
                    try(Socket socket=new Socket()) {
                        socket.connect(new InetSocketAddress(target,PORT),10000); socket.setSoTimeout(120000);
                        OutputStream out=socket.getOutputStream();
                        String encoded=URLEncoder.encode(name,"UTF-8").replace("+","%20");
                        String headers="POST /upload HTTP/1.1\r\nHost: "+target+"\r\nX-File-Name: "+encoded+"\r\nContent-Length: "+size+"\r\nConnection: close\r\n\r\n";
                        out.write(headers.getBytes(StandardCharsets.US_ASCII));
                        InputStream input=getContentResolver().openInputStream(uri);
                        if(input==null)throw new IOException("Cannot open "+name);
                        byte[] buffer=new byte[65536]; long sent=0; int n;
                        try(InputStream src=input) {
                            while((n=src.read(buffer))!=-1) {
                                out.write(buffer,0,n); sent+=n;
                                final int pct=(int)Math.min(99,(sent*100L)/Math.max(1,size));
                                runOnUiThread(() -> { progress.setProgress(pct); progressText.setText("Sending "+current+" • "+pct+"%"); });
                            }
                        }
                        out.flush();
                        BufferedReader response=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.US_ASCII));
                        String line=response.readLine();
                        if(line==null || !line.contains("200"))throw new IOException("Receiver rejected "+name);
                    }
                    done++;
                }
                runOnUiThread(() -> { progress.setProgress(100); progressText.setText("All files sent successfully."); status.setText("Transfer complete."); toast("Files sent."); });
            } catch(Exception e) {
                String msg=e.getMessage()==null?"Connection failed":e.getMessage();
                runOnUiThread(() -> { progressText.setText("Transfer failed: "+msg); status.setText("Check both phones are on the same Wi-Fi/hotspot."); });
            } finally {
                sending=false; runOnUiThread(() -> sendButton.setEnabled(true));
            }
        });
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
    @Override protected void onDestroy() {
        stopServer(); stopDiscovery(); executor.shutdownNow(); super.onDestroy();
    }
}
