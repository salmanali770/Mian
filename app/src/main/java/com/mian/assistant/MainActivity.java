package com.mian.assistant;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.widget.*;
import java.util.*;
import java.util.regex.*;

public class MainActivity extends Activity {
  TextView out; TextToSpeech tts;

  @Override public void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER); l.setPadding(40,40,40,40); l.setBackgroundColor(0xFF0C0D1C);
    out = new TextView(this); out.setTextSize(20); out.setGravity(Gravity.CENTER); out.setTextColor(0xFFFFFFFF); out.setPadding(0,0,0,80);
    out.setText("Assalam o alaikum! Main MIAN hoon.");
    Button mic = new Button(this); mic.setText("MIAN\n🎤 Bolein"); mic.setTextSize(30); mic.setTextColor(0xFFFFFFFF); mic.setBackgroundResource(R.drawable.orb);
    mic.setOnClickListener(v -> listen());
    int size = (int)(240 * getResources().getDisplayMetrics().density);
    l.addView(out); l.addView(mic, new LinearLayout.LayoutParams(size, size)); setContentView(l);
    tts = new TextToSpeech(this, s -> {});
    requestPermissions(new String[]{Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE}, 1);
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); listen(); }

  @Override protected void onPostCreate(Bundle b) { super.onPostCreate(b); if (b == null) listen(); }
  void listen() {
    Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-PK");
    try { startActivityForResult(i, 2); } catch (Exception e) { say("Google voice typing install karein"); }
  }

  @Override protected void onActivityResult(int req, int res, Intent d) {
    if (req != 2 || res != RESULT_OK || d == null) return;
    ArrayList<String> r = d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
    if (r != null && !r.isEmpty()) handle(r.get(0));
  }

  void say(String s) { out.setText(s); tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "m"); }

  void handle(String raw) {
    String t = raw.toLowerCase(Locale.US).trim().replaceAll("what'?s ?app", "whatsapp");
    Matcher m = Pattern.compile("^(?:whatsapp (?:kholo |khol kar |par )?(?:aur )?)?(.+?) ko (?:whatsapp )?(?:par )?(?:message|msg)(?: karo| kar do| bhejo| likho)?(?: (?:ke|kay|ki))? (.+)$").matcher(t);
    if (m.find()) { contact(m.group(1), false, m.group(2)); return; }
    m = Pattern.compile("^(.+?) ko (?:call|phone)").matcher(t);
    if (m.find()) { contact(m.group(1), true, null); return; }
    if (t.matches(".*\\b(kholo|kholen|kholdo|khol|open|chalao)\\b.*")) { openApp(t, raw); return; }
    say("Samajh nahi aaya: " + raw);
  }

  void contact(String name, boolean call, String msg) {
    if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != 0) { say("Contacts ki permission dein"); return; }
    LinkedHashMap<String,String> exact = new LinkedHashMap<>(), part = new LinkedHashMap<>();
    try (Cursor c = getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
      while (c != null && c.moveToNext()) {
        String n = c.getString(0), num = c.getString(1);
        if (n == null || num == null) continue;
        num = num.replaceAll("[^0-9+]", "");
        String label = n + "  " + num;
        if (n.equalsIgnoreCase(name)) exact.put(label, num);
        else if (n.toLowerCase(Locale.US).contains(name)) part.put(label, num);
      }
    }
    Map<String,String> found = exact.isEmpty() ? part : exact;
    if (found.isEmpty()) { say(name + " contacts mein nahi mila"); return; }
    String[] labels = found.keySet().toArray(new String[0]);
    new AlertDialog.Builder(this).setTitle(call ? "Kis ko call karoon?" : "Kis ko message karoon?")
      .setItems(labels, (dg, i) -> act(found.get(labels[i]), call, msg))
      .setNegativeButton("Cancel", null).show();
  }

  void act(String num, boolean call, String msg) {
    try {
      if (call) {
        boolean ok = checkSelfPermission(Manifest.permission.CALL_PHONE) == 0;
        startActivity(new Intent(ok ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(num))));
      } else {
        String n = num.startsWith("+") ? num.substring(1) : num.startsWith("00") ? num.substring(2) : num.startsWith("0") ? "92" + num.substring(1) : num;
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + n + "?text=" + Uri.encode(msg))));
        say("Send ka button daba dein");
      }
    } catch (Exception e) { say("Ye kaam nahi ho saka"); }
  }

  void openApp(String t, String raw) {
    String want = t.replaceAll("\\b(kholo|kholen|kholdo|khol|do|open|chalao|karo|kar|app|application|ko|zara|mera|meri|mujhe|please|mian)\\b", "").replaceAll("[^a-z0-9]", "");
    Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    String pkg = null, found = "";
    int best = 0;
    for (ResolveInfo r : getPackageManager().queryIntentActivities(q, 0)) {
      String name = r.loadLabel(getPackageManager()).toString();
      String label = name.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "");
      if (label.isEmpty() || want.isEmpty()) continue;
      int score = label.equals(want) ? 3 : (label.length() > 2 && want.contains(label)) ? 2 : (want.length() > 2 && label.contains(want)) ? 1 : 0;
      if (score > best) { best = score; pkg = r.activityInfo.packageName; found = name; }
    }
    if (pkg == null) { say("Maine suna: " + raw + ". Ye app nahi mili"); return; }
    say(found + " khol raha hoon");
    startActivity(getPackageManager().getLaunchIntentForPackage(pkg));
  }

  @Override protected void onDestroy() { tts.shutdown(); super.onDestroy(); }
}
