package io.github.kimhyunjik.englishstudy;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** GitHub latest release -> manifest -> verified, identically signed APK -> system installer. */
final class UpdateManager {
    private final Activity activity;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean();
    private boolean pendingInstall;
    private boolean installerOpened;
    private ProgressDialog progress;
    UpdateManager(Activity activity) {
        this.activity = activity;
        pendingInstall=activity.getSharedPreferences("updates",0).getBoolean("pendingInstall",false);
    }
    private void ui(Runnable action) { activity.runOnUiThread(() -> { if (!activity.isFinishing() && !activity.isDestroyed()) action.run(); }); }
    void check(boolean manual) {
        if (!manual && (pendingInstall || installerOpened)) return;
        if (!busy.compareAndSet(false, true)) { if (manual) toast("업데이트 확인 또는 다운로드 중이에요."); return; }
        executor.execute(() -> {
            try {
                JSONObject release = json("https://api.github.com/repos/" + BuildConfig.UPDATE_REPOSITORY + "/releases/latest");
                if (release.optBoolean("draft") || release.optBoolean("prerelease")) throw new Exception("정식 릴리즈가 없어요.");
                JSONArray assets = release.getJSONArray("assets");
                String manifestUrl = null;
                for (int i=0;i<assets.length();i++) {
                    JSONObject asset=assets.getJSONObject(i);
                    if ("update.json".equals(asset.getString("name"))) manifestUrl=asset.getString("browser_download_url");
                }
                if (manifestUrl == null) throw new Exception("업데이트 정보가 아직 게시되지 않았어요.");
                JSONObject manifest = json(manifestUrl);
                long version = manifest.getLong("versionCode");
                if (version <= BuildConfig.VERSION_CODE) { if (manual) toast("최신 버전이에요. v" + BuildConfig.VERSION_NAME); return; }
                String apkUrl = manifest.getString("apkUrl");
                String hash = manifest.getString("sha256");
                if (!hash.matches("[a-fA-F0-9]{64}") || !isReleaseUrl(apkUrl)) throw new Exception("올바르지 않은 업데이트 정보예요.");
                ui(() -> new AlertDialog.Builder(activity).setTitle("새 버전 v" + manifest.optString("versionName"))
                        .setMessage("학습 기록을 유지하며 업데이트해요.\n\n" + manifest.optString("notes", "개선된 새 버전입니다."))
                        .setNegativeButton("나중에", null).setPositiveButton("다운로드", (d,w) -> download(apkUrl, hash, version)).show());
            } catch (Exception e) { if (manual) toast("업데이트를 확인하지 못했어요. 인터넷 연결과 릴리즈를 확인한 후 다시 시도해주세요."); }
            finally { busy.set(false); }
        });
    }
    private static boolean isReleaseUrl(String url) {
        return url.startsWith("https://github.com/" + BuildConfig.UPDATE_REPOSITORY + "/releases/download/");
    }
    private static HttpURLConnection connection(String address) throws Exception {
        URL url = new URL(address);
        for (int redirect=0;redirect<6;redirect++) {
            String host=url.getHost();
            if (!"https".equals(url.getProtocol()) || !(host.equals("api.github.com") || host.equals("github.com")
                    || host.equals("release-assets.githubusercontent.com") || host.equals("objects.githubusercontent.com"))) throw new Exception("Untrusted download host");
            HttpURLConnection c=(HttpURLConnection)url.openConnection();
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(15000); c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent","EnglishStudy/"+BuildConfig.VERSION_NAME);
            int status=c.getResponseCode();
            if (status>=300 && status<400) { String next=c.getHeaderField("Location"); c.disconnect(); if(next==null)throw new Exception("No redirect"); url=new URL(url,next); continue; }
            if(status!=200){c.disconnect();throw new Exception("HTTP "+status);} return c;
        }
        throw new Exception("Too many redirects");
    }
    private static JSONObject json(String address) throws Exception {
        HttpURLConnection c=connection(address);
        try(InputStream input=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buffer=new byte[8192];int n;
            while((n=input.read(buffer))!=-1){if(out.size()+n>1024*1024)throw new Exception("Metadata too large");out.write(buffer,0,n);}
            return new JSONObject(out.toString(StandardCharsets.UTF_8.name()));
        } finally {c.disconnect();}
    }
    private void download(String url,String expectedHash,long version) {
        if(!busy.compareAndSet(false,true))return;
        progress=new ProgressDialog(activity);progress.setMessage("업데이트를 다운로드하고 있어요…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
        executor.execute(()->{
            File partial=new File(activity.getCacheDir(),"update.apk.part");
            try {
                HttpURLConnection c=connection(url); MessageDigest digest=MessageDigest.getInstance("SHA-256");
                try(InputStream input=c.getInputStream();FileOutputStream out=new FileOutputStream(partial)) {
                    byte[] buffer=new byte[32768];int n;long size=0;
                    while((n=input.read(buffer))!=-1){size+=n;if(size>100*1024*1024)throw new Exception("APK too large");out.write(buffer,0,n);digest.update(buffer,0,n);}
                } finally {c.disconnect();}
                StringBuilder actual=new StringBuilder();for(byte value:digest.digest())actual.append(String.format(java.util.Locale.ROOT,"%02x",value&255));
                if(!actual.toString().equalsIgnoreCase(expectedHash))throw new Exception("SHA256 mismatch");
                verifyPackage(partial,version);
                File target=new File(activity.getCacheDir(),"update.apk");
                if(target.exists()&&!target.delete())throw new Exception("Old update file busy");
                if(!partial.renameTo(target))throw new Exception("Unable to save update");
                activity.getSharedPreferences("updates",0).edit().putLong("downloadedVersion",version).apply();
                ui(()->{dismiss();install();});
            } catch(Exception e) { partial.delete();ui(()->{dismiss();toast("업데이트 파일 검증 또는 다운로드에 실패했어요. 다시 시도해주세요.");}); }
            finally {busy.set(false);}
        });
    }
    private void verifyPackage(File apk,long expectedVersion) throws Exception {
        PackageManager pm=activity.getPackageManager();
        int flag=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo candidate=pm.getPackageArchiveInfo(apk.getAbsolutePath(),flag);
        PackageInfo current=pm.getPackageInfo(activity.getPackageName(),flag);
        if(candidate==null||!activity.getPackageName().equals(candidate.packageName))throw new Exception("Package mismatch");
        long code=Build.VERSION.SDK_INT>=28?candidate.getLongVersionCode():candidate.versionCode;
        if(code!=expectedVersion||code<=BuildConfig.VERSION_CODE)throw new Exception("Version mismatch");
        Signature[] a=Build.VERSION.SDK_INT>=28?candidate.signingInfo.getApkContentsSigners():candidate.signatures;
        Signature[] b=Build.VERSION.SDK_INT>=28?current.signingInfo.getApkContentsSigners():current.signatures;
        if(a==null||b==null||a.length!=b.length)throw new Exception("No signing certificate");
        for(Signature signer:a)if(!Arrays.asList(b).contains(signer))throw new Exception("Signing certificate mismatch");
    }
    private void install() {
        if(!activity.getPackageManager().canRequestPackageInstalls()){
            pendingInstall=true;
            activity.getSharedPreferences("updates",0).edit().putBoolean("pendingInstall",true).apply();
            new AlertDialog.Builder(activity).setTitle("업데이트 설치 허용")
                    .setMessage("이 앱의 ‘알 수 없는 앱 설치’를 허용한 뒤 돌아오면 설치 화면을 열어요.")
                    .setNegativeButton("취소",(d,w)->clearPending())
                    .setPositiveButton("설정 열기",(d,w)->{
                        try{activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())));}
                        catch(Exception e){clearPending();toast("기기 설정에서 이 앱의 설치 권한을 허용해주세요.");}
                    }).show();return;
        }
        clearPending();
        installerOpened=true;
        Uri uri=Uri.parse("content://"+activity.getPackageName()+".updates/update.apk");
        Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri("update",uri));
        try{activity.startActivity(intent);}catch(Exception e){toast("이 기기에서 APK 설치 화면을 열 수 없어요.");}
    }
    private void clearPending(){pendingInstall=false;activity.getSharedPreferences("updates",0).edit().putBoolean("pendingInstall",false).apply();}
    void resumeInstall(){
        if(pendingInstall&&activity.getPackageManager().canRequestPackageInstalls()){
            long expected=activity.getSharedPreferences("updates",0).getLong("downloadedVersion",0);
            try{verifyPackage(new File(activity.getCacheDir(),"update.apk"),expected);install();}
            catch(Exception e){clearPending();toast("업데이트 파일을 다시 받아주세요.");}
        }
    }
    private void toast(String message){ui(()->Toast.makeText(activity,message,Toast.LENGTH_LONG).show());}
    private void dismiss(){if(progress!=null){progress.dismiss();progress=null;}}
    void close(){executor.shutdownNow();dismiss();}
}
