package ir.todaytodo.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.icu.text.SimpleDateFormat;
import android.icu.util.Calendar;
import android.icu.util.ULocale;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BLUE = 0xff1769e9, GREEN = 0xff15935c,
            DARK = 0xff191d25, GRAY = 0xff646b76, LINE = 0xffe7e9ed;
    private static final ULocale FA = new ULocale("fa_IR@calendar=persian");
    private TextView title;
    private Button dateButton;
    private Date selectedDate;
    private LinearLayout list;
    private JSONArray tasks;
    private String displayedDay;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updateDay = new Runnable() {
        @Override public void run() {
            if (!day(new Date()).equals(displayedDay)) render();
            handler.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null && state.containsKey("selectedDate")) {
            selectedDate = new Date(state.getLong("selectedDate"));
        }
        try { tasks = new JSONArray(getPreferences(MODE_PRIVATE).getString("tasks", "[]")); }
        catch (JSONException e) { tasks = new JSONArray(); }
        LinearLayout root = column();
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(0xffffffff);
        root.setPadding(dp(18), dp(14), dp(18), dp(18));
        setContentView(root);

        title = text("", 28, DARK);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(12), 0, dp(8));
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout days = new LinearLayout(this);
        days.setGravity(Gravity.CENTER_VERTICAL);
        Button next = new Button(this);
        next.setText("بعد ›");
        next.setContentDescription("روز بعد");
        next.setOnClickListener(v -> moveDay(1));
        dateButton = new Button(this);
        dateButton.setTextColor(BLUE);
        dateButton.setOnClickListener(v -> pickDate(currentDate(), this::selectDate));
        Button prev = new Button(this);
        prev.setText("‹ قبل");
        prev.setContentDescription("روز قبل");
        prev.setOnClickListener(v -> moveDay(-1));
        days.addView(next, new LinearLayout.LayoutParams(-2, -2));
        days.addView(dateButton, new LinearLayout.LayoutParams(0, -2, 1));
        days.addView(prev, new LinearLayout.LayoutParams(-2, -2));
        root.addView(days, new LinearLayout.LayoutParams(-1, -2));

        Button today = new Button(this, null, android.R.attr.borderlessButtonStyle);
        today.setText("برو به امروز");
        today.setTextColor(BLUE);
        today.setOnClickListener(v -> { selectedDate = null; render(); });
        LinearLayout.LayoutParams todayParams = new LinearLayout.LayoutParams(-2, -2);
        todayParams.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(today, todayParams);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        list = column();
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));

        Button add = new Button(this);
        add.setText("+ افزودن تسک");
        add.setTextSize(20);
        add.setTextColor(0xffffffff);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BLUE);
        bg.setCornerRadius(dp(13));
        add.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x44ffffff), bg, null));
        LinearLayout.LayoutParams bottom = new LinearLayout.LayoutParams(-1, -2);
        bottom.topMargin = dp(12);
        add.setMinHeight(dp(56));
        root.addView(add, bottom);
        add.setOnClickListener(v -> showAdd());
    }

    @Override protected void onResume() {
        super.onResume();
        render();
        handler.postDelayed(updateDay, 1000);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(updateDay);
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (selectedDate != null) state.putLong("selectedDate", selectedDate.getTime());
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }
    private TextView text(String value, int size, int color) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        return v;
    }
    private String day(Date date) { return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date); }
    private String persian(Date date) {
        return new SimpleDateFormat("d MMMM y", FA).format(date);
    }
    private Date currentDate() { return selectedDate == null ? new Date() : selectedDate; }
    private void selectDate(Date date) {
        selectedDate = day(date).equals(day(new Date())) ? null : date;
        render();
    }
    private void moveDay(int delta) {
        Calendar cal = Calendar.getInstance(FA);
        cal.setTime(currentDate());
        cal.add(Calendar.DAY_OF_MONTH, delta);
        selectDate(cal.getTime());
    }
    private interface DateChoice { void accept(Date date); }
    private NumberPicker picker(int min, int max, int value, String description) {
        NumberPicker p = new NumberPicker(this);
        p.setMinValue(min);
        p.setMaxValue(max);
        p.setValue(value);
        p.setWrapSelectorWheel(false);
        p.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
        p.setContentDescription(description);
        return p;
    }
    private void pickDate(Date initial, DateChoice choice) {
        Calendar base = Calendar.getInstance(FA);
        base.setTime(initial);
        int initialYear = base.get(Calendar.YEAR);
        NumberPicker year = picker(Math.min(1300, initialYear), Math.max(1500, initialYear), initialYear, "سال");
        NumberPicker month = picker(1, 12, base.get(Calendar.MONTH) + 1, "ماه");
        month.setDisplayedValues(new String[]{"فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
                "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"});
        android.icu.text.NumberFormat digits = android.icu.text.NumberFormat.getIntegerInstance(FA);
        digits.setGroupingUsed(false);
        year.setFormatter(v -> digits.format(v));
        NumberPicker dayPicker = picker(1, base.getActualMaximum(Calendar.DAY_OF_MONTH),
                base.get(Calendar.DAY_OF_MONTH), "روز");
        dayPicker.setFormatter(v -> digits.format(v));
        Runnable updateLimit = () -> {
            Calendar c = chosenCalendar(year.getValue(), month.getValue(), 1);
            int max = c.getActualMaximum(Calendar.DAY_OF_MONTH);
            int keep = Math.min(dayPicker.getValue(), max);
            dayPicker.setMaxValue(max);
            dayPicker.setValue(keep);
            dayPicker.setWrapSelectorWheel(false);
        };
        year.setOnValueChangedListener((p, old, value) -> updateLimit.run());
        month.setOnValueChangedListener((p, old, value) -> updateLimit.run());
        LinearLayout wheels = new LinearLayout(this);
        wheels.setPadding(dp(12), 0, dp(12), 0);
        wheels.setGravity(Gravity.CENTER);
        wheels.addView(dayPicker, new LinearLayout.LayoutParams(0, -2, 1));
        wheels.addView(month, new LinearLayout.LayoutParams(0, -2, 2));
        wheels.addView(year, new LinearLayout.LayoutParams(0, -2, 1));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("انتخاب تاریخ شمسی")
                .setView(wheels).setNegativeButton("انصراف", null)
                .setPositiveButton("انتخاب", (d, w) -> choice.accept(chosenCalendar(year.getValue(),
                        month.getValue(), dayPicker.getValue()).getTime())).show();
        dialog.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    }
    private Calendar chosenCalendar(int year, int month, int day) {
        Calendar c = Calendar.getInstance(FA);
        c.clear();
        c.set(year, month - 1, day, 12, 0, 0);
        return c;
    }
    private void save() {
        getPreferences(MODE_PRIVATE).edit().putString("tasks", tasks.toString()).apply();
    }
    private void render() {
        list.removeAllViews();
        Date shown = currentDate();
        displayedDay = day(new Date());
        String shownDay = day(shown);
        String date = persian(shown);
        title.setText(shownDay.equals(displayedDay) ? "تسک‌های امروز" : "تسک‌های روز");
        dateButton.setText(date);
        dateButton.setContentDescription("انتخاب تاریخ، " + date);
        for (int group = 0; group < 2; group++) {
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject task = tasks.optJSONObject(i);
                if (task != null && shownDay.equals(task.optString("day"))
                        && task.optBoolean("done") == (group == 1)) addRow(task, i, date);
            }
        }
        if (list.getChildCount() == 0) {
            TextView empty = text("برای این روز تسکی ثبت نشده", 17, GRAY);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(65), 0, 0);
            list.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
    }
    private void addRow(JSONObject task, int index, String date) {
        boolean done = task.optBoolean("done");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(62));
        row.setPadding(0, dp(5), 0, dp(5));
        TextView stamp = text(date, 13, GRAY);
        row.addView(stamp, new LinearLayout.LayoutParams(-2, -2));
        TextView name = text(task.optString("name"), 17, done ? GRAY : DARK);
        name.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        name.setPaddingRelative(dp(12), 0, dp(4), 0);
        if (done) name.setPaintFlags(name.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        CheckBox check = new CheckBox(this);
        check.setButtonTintList(new ColorStateList(new int[][]{
                {android.R.attr.state_checked}, {}}, new int[]{GREEN, GRAY}));
        check.setContentDescription("وضعیت «" + task.optString("name") + "»");
        check.setChecked(done);
        row.addView(check, new LinearLayout.LayoutParams(dp(48), dp(48)));
        check.setOnCheckedChangeListener((button, checked) -> {
            try { task.put("done", checked); save(); render(); }
            catch (JSONException e) { showError(); }
        });
        View.OnLongClickListener delete = v -> {
            new AlertDialog.Builder(this).setTitle("حذف تسک؟").setMessage(task.optString("name"))
                .setNegativeButton("انصراف", null).setPositiveButton("حذف", (d, w) -> {
                    tasks.remove(index); save(); render();
                }).show().getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            return true;
        };
        row.setOnLongClickListener(delete);
        name.setOnLongClickListener(delete);
        list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        View divider = new View(this);
        divider.setBackgroundColor(LINE);
        list.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
    }
    private void showError() {
        Toast.makeText(this, "ذخیرهٔ تسک ممکن نشد", Toast.LENGTH_SHORT).show();
    }
    private void showAdd() {
        LinearLayout body = column();
        body.setPadding(dp(22), dp(8), dp(22), dp(8));
        EditText input = new EditText(this);
        input.setHint("نام تسک");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        body.addView(input, new LinearLayout.LayoutParams(-1, -2));
        final Date[] due = {currentDate()};
        Button date = new Button(this);
        date.setText("انتخاب تاریخ: " + persian(due[0]));
        date.setTextColor(BLUE);
        date.setOnClickListener(v -> pickDate(due[0], picked -> {
            due[0] = picked;
            date.setText("انتخاب تاریخ: " + persian(picked));
        }));
        body.addView(date, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("افزودن تسک جدید")
                .setView(body).setNegativeButton("انصراف", null)
                .setPositiveButton("افزودن", null).create();
        dialog.setOnShowListener(d -> {
            dialog.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) { input.setError("نام تسک را بنویس"); return; }
                try {
                    tasks.put(new JSONObject().put("name", name).put("day", day(due[0])).put("done", false));
                    save(); selectDate(due[0]); dialog.dismiss();
                } catch (JSONException e) { showError(); }
            });
            input.setOnEditorActionListener((v, action, event) -> {
                if (action != EditorInfo.IME_ACTION_DONE) return false;
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                return true;
            });
            input.requestFocus();
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
    }
}
