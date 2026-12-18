package in.kunal.osintkit;

import android.app.Dialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import in.kunal.osintkit.modules.InstagramProfile;

/**
 * A visual Instagram profile: avatar, counts, and a grid of posts, reels and
 * highlight covers that you can open and play inside the app.
 *
 * <p>Reads the same public endpoint a logged-out browser uses. Images and videos
 * are fetched from Instagram's CDN at the URLs that endpoint returns.
 */
public class InstagramActivity extends AppCompatActivity {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_POSTS = 1;
    private static final int FILTER_REELS = 2;
    private static final int FILTER_HIGHLIGHTS = 3;

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final List<Media> media = new ArrayList<>();
    private final List<Media> shown = new ArrayList<>();

    private TextInputEditText user;
    private MaterialButton go;
    private LinearProgressIndicator progress;
    private View profilePane;
    private View rawPane;
    private ImageView avatar;
    private TextView name;
    private TextView handle;
    private TextView stats;
    private TextView badges;
    private TextView note;
    private ChipGroup filterChips;
    private ChipGroup rawChips;
    private RecyclerView grid;
    private RecyclerView detailsList;
    private RecyclerView rawList;
    private ResultAdapter detailsAdapter;
    private RawAdapter rawAdapter;
    private MediaAdapter mediaAdapter;

    private int filter = FILTER_ALL;

    /** One tile in the grid. */
    private static class Media {
        final String thumb;
        final String url;
        final String kind;
        final String label;
        final String permalink;
        final int source;

        Media(String thumb, String url, String kind, String label, String permalink, int source) {
            this.thumb = thumb;
            this.url = url;
            this.kind = kind;
            this.label = label;
            this.permalink = permalink;
            this.source = source;
        }

        boolean isVideo() {
            return "video".equalsIgnoreCase(kind);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_instagram);

        MaterialToolbar bar = findViewById(R.id.bar);
        bar.setNavigationIcon(R.drawable.ic_back);
        bar.setNavigationOnClickListener(v -> finish());

        user = findViewById(R.id.user);
        go = findViewById(R.id.go);
        progress = findViewById(R.id.progress);
        profilePane = findViewById(R.id.profilePane);
        rawPane = findViewById(R.id.rawPane);
        avatar = findViewById(R.id.avatar);
        name = findViewById(R.id.name);
        handle = findViewById(R.id.handle);
        stats = findViewById(R.id.stats);
        badges = findViewById(R.id.badges);
        note = findViewById(R.id.note);
        filterChips = findViewById(R.id.filterChips);
        rawChips = findViewById(R.id.rawChips);
        grid = findViewById(R.id.grid);
        detailsList = findViewById(R.id.detailsList);
        rawList = findViewById(R.id.rawList);
        TabLayout tabs = findViewById(R.id.tabs);

        mediaAdapter = new MediaAdapter(shown, this::open);
        grid.setLayoutManager(new GridLayoutManager(this, 2));
        grid.setAdapter(mediaAdapter);
        grid.setNestedScrollingEnabled(false);

        detailsAdapter = new ResultAdapter();
        detailsList.setLayoutManager(new LinearLayoutManager(this));
        detailsList.setAdapter(detailsAdapter);
        detailsList.setHasFixedSize(true);

        rawAdapter = new RawAdapter();
        rawList.setLayoutManager(new LinearLayoutManager(this));
        rawList.setAdapter(rawAdapter);
        rawList.setHasFixedSize(true);
        rawList.setItemViewCacheSize(4);

        rawChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                rawAdapter.filter(null);
                return;
            }
            View chip = group.findViewById(checkedIds.get(0));
            rawAdapter.filter(chip == null || chip.getTag() == null
                    ? null : String.valueOf(chip.getTag()));
        });

        buildFilterChips();

        tabs.addTab(tabs.newTab().setText("Profile"));
        tabs.addTab(tabs.newTab().setText("Details"));
        tabs.addTab(tabs.newTab().setText("Raw"));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int i = tab.getPosition();
                profilePane.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
                detailsList.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
                rawPane.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        go.setOnClickListener(v -> load());
        user.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO) {
                load();
                return true;
            }
            return false;
        });
    }

    // ------------------------------------------------------------------ load ---

    private void load() {
        String username = user.getText() == null ? "" : user.getText().toString().trim();
        if (username.isEmpty()) {
            Ui.toast(this, "Enter a username");
            return;
        }

        go.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        note.setText("Pulling the public profile…");

        pool.execute(() -> {
            RawLog.begin();
            JSONObject profile = null;
            JSONArray posts = null;
            JSONArray highlights = null;
            String error = null;

            try {
                profile = InstagramProfile.fetchProfile(username);
            } catch (Exception e) {
                error = e.getMessage();
            }
            try {
                posts = InstagramProfile.fetchPosts(username);
            } catch (Exception e) {
                if (error == null) {
                    error = e.getMessage();
                }
            }
            try {
                highlights = InstagramProfile.fetchHighlights(username);
            } catch (Exception e) {
                // highlights are optional; a private or new account may have none
            }
            List<RawLog.Entry> entries = RawLog.end();

            final JSONObject fProfile = profile;
            final JSONArray fPosts = posts;
            final JSONArray fHighlights = highlights;
            final String fError = error;
            final String fName = username;

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                go.setEnabled(true);
                progress.setVisibility(View.GONE);
                render(fName, fProfile, fPosts, fHighlights, fError, entries);
            });
        });
    }

    private void render(String username, JSONObject profile, JSONArray posts,
                        JSONArray highlights, String error, List<RawLog.Entry> entries) {
        media.clear();

        if (profile != null) {
            name.setText(value(profile, "fullName", "—"));
            handle.setText("@" + value(profile, "username", username));

            long followers = profile.optLong("followers", 0);
            long following = profile.optLong("following", 0);
            long postCount = profile.optLong("posts", 0);
            stats.setText(fmt(followers) + " followers  ·  " + fmt(following)
                    + " following  ·  " + fmt(postCount) + " posts");

            List<String> flags = new ArrayList<>();
            if (profile.optBoolean("verified", false)) {
                flags.add("verified");
            }
            if (profile.optBoolean("private", false)) {
                flags.add("private account");
            }
            badges.setText(flags.isEmpty() ? "" : String.join("  ·  ", flags));

            String pic = value(profile, "profilePicture", "");
            ImageLoader.load(avatar, pic);

            detailsAdapter.submit(InstagramProfile.profileRows(profile));
        } else {
            name.setText("—");
            handle.setText("@" + username);
            stats.setText("no profile data");
            badges.setText(error == null ? "" : error);
            ImageLoader.load(avatar, null);

            List<Result> rows = new ArrayList<>();
            rows.add(new Result("Error", error == null ? "lookup failed" : error, Result.BAD));
            detailsAdapter.submit(rows);
        }

        if (posts != null) {
            for (int i = 0; i < posts.length(); i++) {
                JSONObject p = posts.optJSONObject(i);
                if (p == null) {
                    continue;
                }
                JSONObject first = firstMedia(p.optJSONArray("media"));
                String thumb = value(p, "coverUrl", first == null ? "" : value(first, "url", ""));
                String url = first == null ? thumb : value(first, "url", thumb);
                String kind = first == null ? "image" : value(first, "kind", "image");
                String label = value(p, "code", "") + (p.optBoolean("isReel", false) ? "  ·  reel" : "");
                media.add(new Media(thumb, url, kind, label, value(p, "permalink", ""), FILTER_POSTS));
            }
        }

        if (highlights != null) {
            for (int i = 0; i < highlights.length(); i++) {
                JSONObject h = highlights.optJSONObject(i);
                if (h == null) {
                    continue;
                }
                String cover = value(h, "coverUrl", "");
                media.add(new Media(cover, cover, "image", value(h, "title", "highlight"),
                        "", FILTER_HIGHLIGHTS));
            }
        }

        rawAdapter.setEntries(entries);
        buildRawChips(entries);
        applyFilter(filter);

        note.setText(media.size() == 0
                ? "Nothing public to show — the account may be private, new, or blocked."
                : media.size() + " items  ·  tap a tile to open it");
    }

    private static JSONObject firstMedia(JSONArray arr) {
        return arr == null || arr.length() == 0 ? null : arr.optJSONObject(0);
    }

    // ---------------------------------------------------------------- filters ---

    private void buildFilterChips() {
        filterChips.removeAllViews();
        addFilter("All", FILTER_ALL);
        addFilter("Posts", FILTER_POSTS);
        addFilter("Highlights", FILTER_HIGHLIGHTS);
        Chip first = (Chip) filterChips.getChildAt(0);
        if (first != null) {
            first.setChecked(true);
        }
        filterChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                applyFilter(FILTER_ALL);
                return;
            }
            View chip = group.findViewById(checkedIds.get(0));
            Object tag = chip == null ? null : chip.getTag();
            applyFilter(tag == null ? FILTER_ALL : (Integer) tag);
        });
    }

    private void addFilter(String label, int id) {
        Chip chip = new Chip(this);
        chip.setText(label);
        chip.setTag(id);
        chip.setCheckable(true);
        chip.setTextSize(12f);
        filterChips.addView(chip);
    }

    private void applyFilter(int id) {
        filter = id;
        shown.clear();
        for (Media m : media) {
            if (id == FILTER_ALL || m.source == id) {
                shown.add(m);
            }
        }
        mediaAdapter.notifyDataSetChanged();
    }

    private void buildRawChips(List<RawLog.Entry> entries) {
        rawChips.removeAllViews();
        addRawChip("All", null, true);
        for (String host : rawAdapter.hosts()) {
            addRawChip(host, host, false);
        }
    }

    private void addRawChip(String text, String host, boolean checked) {
        Chip chip = new Chip(this);
        chip.setText(text);
        chip.setTag(host);
        chip.setCheckable(true);
        chip.setChecked(checked);
        chip.setTextSize(12f);
        rawChips.addView(chip);
    }

    // ------------------------------------------------------------------ open ---

    private void open(Media m) {
        if (m.url == null || m.url.isEmpty()) {
            Ui.toast(this, "No media URL for this item");
            return;
        }
        if (m.isVideo()) {
            playVideo(m.url);
        } else {
            showImage(m.thumb.isEmpty() ? m.url : m.thumb, m.permalink);
        }
    }

    private void playVideo(String url) {
        VideoView video = new VideoView(this);
        MediaController controller = new MediaController(this);
        controller.setAnchorView(video);
        video.setMediaController(controller);
        video.setVideoURI(Uri.parse(url));
        video.setOnPreparedListener(mp -> video.start());
        video.setOnErrorListener((mp, what, extra) -> {
            Ui.toast(this, "This video would not play — Instagram links expire");
            return true;
        });

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF000000);
        frame.addView(video, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(frame);
        dialog.setOnDismissListener(d -> video.stopPlayback());
        dialog.show();
    }

    private void showImage(String url, String permalink) {
        ImageView view = new ImageView(this);
        view.setAdjustViewBounds(true);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ImageLoader.load(view, url);
        view.setOnClickListener(v -> {
            if (permalink != null && !permalink.isEmpty()) {
                Ui.open(this, permalink);
            }
        });

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF000000);
        frame.addView(view, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(frame);
        frame.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    // ---------------------------------------------------------------- helpers ---

    private static String value(JSONObject o, String key, String fallback) {
        if (o == null) {
            return fallback;
        }
        String v = o.optString(key, "").trim();
        return v.isEmpty() || "null".equals(v) ? fallback : v;
    }

    private static String fmt(long v) {
        return String.format(Locale.US, "%,d", v);
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }

    // --------------------------------------------------------------- adapter ---

    private static class MediaAdapter extends RecyclerView.Adapter<MediaAdapter.VH> {

        interface OnMediaClick {
            void onMedia(Media media);
        }

        private final List<Media> items;
        private final OnMediaClick listener;

        MediaAdapter(List<Media> items, OnMediaClick listener) {
            this.items = items;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_media, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Media m = items.get(position);
            holder.play.setVisibility(m.isVideo() ? View.VISIBLE : View.GONE);
            holder.label.setText(m.label);
            ImageLoader.load(holder.thumb, m.thumb);
            holder.itemView.setOnClickListener(v -> listener.onMedia(m));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ImageView thumb;
            final ImageView play;
            final TextView label;

            VH(View v) {
                super(v);
                thumb = v.findViewById(R.id.thumb);
                play = v.findViewById(R.id.play);
                label = v.findViewById(R.id.label);
            }
        }
    }
}
