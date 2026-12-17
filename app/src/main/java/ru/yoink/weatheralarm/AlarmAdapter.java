package ru.yoink.weatheralarm;

import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.widget.SwitchCompat;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AlarmAdapter extends RecyclerView.Adapter<AlarmAdapter.Holder> {

    public interface Listener {
        void onToggle(Alarm alarm, boolean enabled);
        void onOpen(Alarm alarm);
    }

    private final List<Alarm> items = new ArrayList<>();
    private final Listener listener;

    public AlarmAdapter(Listener l) { listener = l; }

    public void submit(List<Alarm> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    public Alarm itemAt(int pos) { return items.get(pos); }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_alarm, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder h, int position) {
        Alarm a = items.get(position);
        h.time.setText(String.format(Locale.getDefault(), "%02d:%02d", a.hour, a.minute));
        String sound = a.soundMode == Alarm.SOUND_FIXED
                ? Sounds.labelForName(a.fixedSound) : "по погоде";
        h.info.setText(Alarm.daysLabel(a.daysMask) + " · " + sound + (a.vibrate ? " · вибро" : ""));
        h.label.setVisibility(a.label.isEmpty() ? View.GONE : View.VISIBLE);
        h.label.setText(a.label);
        h.itemView.setAlpha(a.enabled ? 1f : 0.45f);
        h.toggle.setOnCheckedChangeListener(null);
        h.toggle.setChecked(a.enabled);
        h.toggle.setOnCheckedChangeListener((b, checked) -> {
            b.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            listener.onToggle(a, checked);
        });
        h.itemView.setOnClickListener(v -> listener.onOpen(a));
    }

    @Override public int getItemCount() { return items.size(); }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView time, info, label;
        final SwitchCompat toggle;
        Holder(@NonNull View v) {
            super(v);
            time = v.findViewById(R.id.alarmTime);
            info = v.findViewById(R.id.alarmInfo);
            label = v.findViewById(R.id.alarmLabel);
            toggle = v.findViewById(R.id.alarmSwitch);
        }
    }
}