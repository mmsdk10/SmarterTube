package com.liskovsoft.smartyoutubetv2.mobile.ui.browse;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.sharedutils.helpers.DateHelper;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.text.SimpleDateFormat;

/**
 * Flat list of video cards. Used both for grid sections and (horizontally) inside shelves.
 * The card width is fixed per adapter; the thumbnail keeps a 16:9 ratio.
 * <p>
 * Public so the phone Search screen ({@code mobile.ui.search}) can reuse the same card.
 */
public class VideoCardAdapter extends RecyclerView.Adapter<VideoCardAdapter.ViewHolder> {
    public interface OnVideoAction {
        void onVideo(Video video);
    }

    private int mCardWidth;
    private final OnVideoAction mClick;
    private final OnVideoAction mLongClick;
    private final List<Video> mVideos = new ArrayList<>();
    private final boolean mShowWatchProgress;
    private int mSortMode = VideoSortHelper.DEFAULT;
    private Video mLastSourceVideo;

    public VideoCardAdapter(int cardWidth, OnVideoAction click, OnVideoAction longClick) {
        this(cardWidth, click, longClick, true);
    }

    public VideoCardAdapter(int cardWidth, OnVideoAction click, OnVideoAction longClick,
                            boolean showWatchProgress) {
        mCardWidth = cardWidth;
        mClick = click;
        mLongClick = longClick;
        mShowWatchProgress = showWatchProgress;
    }

    /**
     * Update the per-card width (e.g. after an orientation change, where the grid span
     * and therefore the column width change). The host activities declare
     * {@code configChanges="orientation|..."} so they are NOT recreated on rotation -
     * the fragment re-reads the span and calls this to keep card width == column width.
     */
    public void setCardWidth(int cardWidth) {
        if (mCardWidth != cardWidth) {
            mCardWidth = cardWidth;
            notifyItemRangeChanged(0, mVideos.size());
        }
    }

    public void setVideos(List<Video> videos) {
        int oldCount = mVideos.size();
        int newCount = videos != null ? videos.size() : 0;
        mVideos.clear();
        if (videos != null) {
            mVideos.addAll(videos);
            mLastSourceVideo = videos.isEmpty() ? null : videos.get(videos.size() - 1);
        }
        VideoSortHelper.sort(mVideos, mSortMode);
        int sharedCount = Math.min(oldCount, newCount);
        if (sharedCount > 0) {
            notifyItemRangeChanged(0, sharedCount);
        }
        if (oldCount > newCount) {
            notifyItemRangeRemoved(newCount, oldCount - newCount);
        } else if (newCount > oldCount) {
            notifyItemRangeInserted(oldCount, newCount - oldCount);
        }
    }

    /**
     * Append a continuation's new tail with a range-insert instead of a full
     * {@code notifyDataSetChanged}. Used by shelves so a horizontally-scrolled row keeps
     * its scroll position when more items page in — a full reset (or re-setting the
     * adapter on the row) would snap the shelf back to the start.
     */
    public void appendVideos(List<Video> videos) {
        if (videos == null || videos.isEmpty()) {
            return;
        }
        int start = mVideos.size();
        List<Video> oldVideos = mSortMode == VideoSortHelper.DEFAULT
                ? null : new ArrayList<>(mVideos);
        mVideos.addAll(videos);
        mLastSourceVideo = videos.get(videos.size() - 1);
        if (mSortMode == VideoSortHelper.DEFAULT) {
            notifyItemRangeInserted(start, videos.size());
        } else {
            VideoSortHelper.sort(mVideos, mSortMode);
            dispatchListDiff(oldVideos);
        }
    }

    public void setSortMode(int sortMode) {
        if (mSortMode == sortMode) {
            return;
        }
        mSortMode = sortMode;
        List<Video> oldVideos = new ArrayList<>(mVideos);
        VideoSortHelper.sort(mVideos, mSortMode);
        dispatchListDiff(oldVideos);
    }

    private void dispatchListDiff(List<Video> oldVideos) {
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldVideos.size();
            }

            @Override
            public int getNewListSize() {
                return mVideos.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                Video oldVideo = oldVideos.get(oldItemPosition);
                Video newVideo = mVideos.get(newItemPosition);
                if (oldVideo == newVideo) {
                    return true;
                }
                if (oldVideo == null || newVideo == null) {
                    return false;
                }
                if (oldVideo.videoId != null || newVideo.videoId != null) {
                    return TextUtils.equals(oldVideo.videoId, newVideo.videoId);
                }
                return oldVideo.getId() == newVideo.getId();
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return oldVideos.get(oldItemPosition) == mVideos.get(newItemPosition);
            }
        });
        diff.dispatchUpdatesTo(this);
    }

    public void clear() {
        int count = mVideos.size();
        mVideos.clear();
        mLastSourceVideo = null;
        if (count > 0) {
            notifyItemRangeRemoved(0, count);
        }
    }

    public void remove(List<Video> videos) {
        if (videos == null || videos.isEmpty()) {
            return;
        }
        for (int i = mVideos.size() - 1; i >= 0; i--) {
            if (videos.contains(mVideos.get(i))) {
                mVideos.remove(i);
                notifyItemRemoved(i);
            }
        }
    }

    public Video getLast() {
        return mLastSourceVideo != null ? mLastSourceVideo : (mVideos.isEmpty() ? null : mVideos.get(mVideos.size() - 1));
    }

    @Override
    public int getItemCount() {
        return mVideos.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.mobile_video_card, parent, false);
        if (view.getLayoutParams() != null) {
            view.getLayoutParams().width = mCardWidth;
        }
        ViewHolder holder = new ViewHolder(view);
        holder.thumbFrame.getLayoutParams().height = mCardWidth * 9 / 16;
        return holder;
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        // Re-apply width on every bind so setCardWidth() (orientation change) resizes
        // recycled cards, keeping each card the width of its grid column.
        if (holder.itemView.getLayoutParams() != null) {
            holder.itemView.getLayoutParams().width = mCardWidth;
        }
        holder.thumbFrame.getLayoutParams().height = mCardWidth * 9 / 16;

        Video video = mVideos.get(position);
        holder.title.setText(video.getTitle());
        String author = video.getAuthor();
        holder.author.setText(author != null ? author : "");

        String date = getDateLabel(video);
        holder.date.setText(date);
        holder.date.setVisibility(TextUtils.isEmpty(date) ? View.GONE : View.VISIBLE);

        // Duration/length badge overlaid on the thumbnail (YouTube-style). video.badge holds
        // the duration text ("12:34") for normal videos and occasionally a label ("LIVE").
        // Explicit GONE branch matters: cards are recycled, so a badge-less video must clear
        // a badge left over from a recycled holder.
        String badge = video.badge;
        if (badge != null && !badge.isEmpty()) {
            holder.duration.setText(badge);
            holder.duration.setVisibility(View.VISIBLE);
        } else {
            holder.duration.setVisibility(View.GONE);
        }

        bindWatchStatus(holder, video);

        Glide.with(holder.itemView.getContext())
                .load(video.getCardImageUrl())
                .into(holder.thumb);

        holder.itemView.setOnClickListener(v -> {
            if (mClick != null) {
                mClick.onVideo(video);
            }
        });
        holder.itemView.setOnLongClickListener(v -> {
            if (mLongClick != null) {
                mLongClick.onVideo(video);
            }
            return true;
        });
    }

    private void bindWatchStatus(ViewHolder holder, Video video) {
        if (!mShowWatchProgress || video == null || video.percentWatched < 0) {
            holder.watchProgress.setVisibility(View.GONE);
            holder.watchStatus.setVisibility(View.GONE);
            return;
        }

        int percent = Math.max(0, Math.min(100, Math.round(video.percentWatched)));
        holder.watchProgress.setProgress(percent);
        holder.watchProgress.setVisibility(View.VISIBLE);

        if (percent == 100) {
            holder.watchStatus.setText(R.string.mobile_video_watch_completed);
        } else if (video.getDurationMs() > 0 && percent > 0) {
            long positionMs = video.getPositionMs();
            if (positionMs <= 0) {
                positionMs = video.getDurationMs() * percent / 100L;
            }
            holder.watchStatus.setText(holder.itemView.getResources().getString(
                    R.string.mobile_video_watch_progress,
                    formatTime(positionMs), formatTime(video.getDurationMs())));
        } else {
            holder.watchStatus.setText(R.string.mobile_video_watch_started);
        }
        holder.watchStatus.setVisibility(View.VISIBLE);
    }

    private static String formatTime(long ms) {
        long totalSeconds = Math.max(0, ms / 1_000L);
        long hours = totalSeconds / 3_600L;
        long minutes = (totalSeconds % 3_600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }

    private static String getDateLabel(Video video) {
        if (video == null) {
            return "";
        }

        if (video.mediaItem != null && video.mediaItem.getPublishedDate() > 0) {
            return formatDateTime(video.mediaItem.getPublishedDate());
        }

        if (video.mediaItem != null && !TextUtils.isEmpty(video.mediaItem.getProductionDate())) {
            String productionDate = video.mediaItem.getProductionDate();
            // ISO dates are formatted for the user; relative YouTube labels are already readable.
            if (productionDate.contains("-")) {
                long parsedDate = DateHelper.toUnixTimeMs(productionDate);
                if (parsedDate > 0) {
                    return formatDateTime(parsedDate);
                }
            }
            return productionDate;
        }

        // Some home/shelf responses only keep the date inside the combined subtitle:
        // "Channel • 2 days ago • 1.2M views".
        String subtitle = video.getSecondTitle() != null ? video.getSecondTitle().toString() : "";
        String[] parts = subtitle.split("\\s*" + java.util.regex.Pattern.quote(Video.TERTIARY_TEXT_DELIM) + "\\s*");
        for (String part : parts) {
            String candidate = part.trim();
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (lower.contains("ago") || lower.contains("since") || lower.contains("siden")
                    || lower.contains("today") || lower.contains("yesterday")
                    || lower.contains("i dag") || lower.contains("i går") || lower.contains("igår")
                    || lower.matches(".*\\b(?:day|days|dag|dage|week|weeks|uge|uger|month|months|måned|måneder)\\b.*")) {
                return candidate;
            }
        }

        return "";
    }

    /** Shows the existing localized date including the exact local time when available. */
    private static String formatDateTime(long timestamp) {
        String date = DateHelper.toShortDate(timestamp, true, true, false);
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(timestamp));
        return date + " " + time;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final View thumbFrame;
        final ImageView thumb;
        final TextView duration;
        final TextView title;
        final TextView author;
        final TextView date;
        final ProgressBar watchProgress;
        final TextView watchStatus;

        ViewHolder(View itemView) {
            super(itemView);
            thumbFrame = itemView.findViewById(R.id.card_thumb_frame);
            thumb = itemView.findViewById(R.id.card_thumb);
            duration = itemView.findViewById(R.id.card_duration);
            title = itemView.findViewById(R.id.card_title);
            author = itemView.findViewById(R.id.card_author);
            date = itemView.findViewById(R.id.card_date);
            watchProgress = itemView.findViewById(R.id.card_watch_progress);
            watchStatus = itemView.findViewById(R.id.card_watch_status);
        }
    }
}
