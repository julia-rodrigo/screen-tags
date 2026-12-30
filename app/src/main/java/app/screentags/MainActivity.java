package app.screentags;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Point;
import android.os.Bundle;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.Toast;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Shows assets/index.html, which only ever loads from inside the app, and does what it asks. */
public class MainActivity extends Activity {
    private static final int PICK = 1;
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private WebView web;

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.night));
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Native");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        Screens.scheduleIfMissing(this);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override protected void onDestroy() {
        work.shutdown();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        web.evaluateJavascript("window.goBack ? goBack() : false", did -> {
            if (!"true".equals(did)) finish();
        });
    }

    private void refresh() { web.evaluateJavascript("window.refresh && refresh()", null); }

    private void say(String text) { runOnUiThread(() -> Toast.makeText(this, text, Toast.LENGTH_LONG).show()); }

    private void updateScreens() {
        work.execute(() -> {
            if (!Screens.update(getApplicationContext())) say("Your phone did not let the lock screen change");
        });
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        work.execute(() -> {
            try {
                Point size = Screens.size(this);
                LockPicture.keepPhoto(this, data.getData(), size.x, size.y);
            } catch (Exception e) {
                Log.e("ScreenTags", "Picture not read", e);
                say("That picture could not be opened");
                return;
            }
            runOnUiThread(this::refresh);
            updateScreens();
        });
    }

    /** Called from the page, on a thread of its own. */
    private class Bridge {
        private final Quotes quotes = new Quotes(MainActivity.this);
        private final Settings settings = new Settings(MainActivity.this);

        @JavascriptInterface public String state() throws JSONException {
            return new JSONObject().put("q", quotes.read()).put("lock", settings.lockScreen())
                    .put("minutes", settings.minutes()).put("motion", settings.motion()).put("finger", settings.finger())
                    .put("font", settings.font()).put("clear", settings.clear()).put("markAll", settings.markAll())
                    .put("photo", LockPicture.photo(MainActivity.this).exists()).toString();
        }

        @JavascriptInterface public void next() { quotes.next(); updateScreens(); }
        @JavascriptInterface public void show(int id) { quotes.show(id); updateScreens(); }
        @JavascriptInterface public void add(String text, String marks) throws JSONException { quotes.add(text, new JSONArray(marks)); updateScreens(); }
        @JavascriptInterface public void edit(int id, String text, String marks) throws JSONException { quotes.edit(id, text, new JSONArray(marks)); updateScreens(); }
        @JavascriptInterface public void remove(int id) { quotes.remove(id); updateScreens(); }

        @JavascriptInterface public void lock(boolean on) { settings.lockScreen(on); if (on) updateScreens(); }
        @JavascriptInterface public void minutes(int m) { settings.minutes(m); Screens.schedule(MainActivity.this); }
        @JavascriptInterface public void move(int id, int to) { quotes.move(id, to); }
        @JavascriptInterface public void font(int f) { settings.font(f); updateScreens(); }
        @JavascriptInterface public void clear(int level) { settings.clear(level); updateScreens(); }
        @JavascriptInterface public void markAll(boolean all) { settings.markAll(all); updateScreens(); }
        @JavascriptInterface public void finger(String f) { settings.finger(f); }
        @JavascriptInterface public void motion(String m) { settings.motion(m); }

        @JavascriptInterface public void paper() {
            work.execute(() -> LockPicture.photo(MainActivity.this).delete());
            work.execute(() -> runOnUiThread(MainActivity.this::refresh));
            updateScreens();
        }

        @JavascriptInterface public void pickPhoto() {
            runOnUiThread(() -> {
                try {
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICK);
                } catch (ActivityNotFoundException e) {
                    say("No picture chooser on this phone");
                }
            });
        }

        @JavascriptInterface public void addWidget() {
            runOnUiThread(() -> {
                AppWidgetManager m = AppWidgetManager.getInstance(MainActivity.this);
                if (!m.isRequestPinAppWidgetSupported()
                        || !m.requestPinAppWidget(new ComponentName(MainActivity.this, QuoteWidget.class), null, null)) {
                    say("Press and hold your home screen, tap Widgets, then find Screen Tags");
                }
            });
        }
    }
}
