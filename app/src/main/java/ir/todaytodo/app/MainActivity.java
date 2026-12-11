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
import java.util.ArrayList;
import java.util.UUID;

public final class MainActivity extends Activity {
    private static final int BLUE = 0xff1769e9, GREEN = 0xff15935c,
            DARK = 0xff191d25, GRAY = 0xff646b76, LINE = 0xffe7e9ed;
    private static final ULocale FA = new ULocale("fa_IR@calendar=persian");
    private LinearLayout list;
    private JSONArray tasks;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try { tasks = new JSONArray(getPreferences(MODE_PRIVATE).getString("tasks", "[]")); }
        catch (JSONException e) { tasks = new JSONArray(); }
        LinearLayout root = column();
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(0xffffffff);
        root.setPadding(dp(18), dp(14), dp(18), dp(18));
        setContentView(root);

        TextView title = text("ریمایندر", 28, DARK);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(12), 0, dp(16));
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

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
    private Date parseDay(String value) {
        try { return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value); }
        catch (java.text.ParseException e) { return null; }
    }
    private String clock(int minutes) {
        return String.format(new Locale("fa", "IR"), "%02d:%02d", minutes / 60, minutes % 60);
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
        ArrayList<Integer> order = new ArrayList<>();
        for (int i = 0; i < tasks.length(); i++) if (tasks.optJSONObject(i) != null) order.add(i);
        order.sort((a, b) -> {
            JSONObject x = tasks.optJSONObject(a), y = tasks.optJSONObject(b);
            String xd = x.optString("day"), yd = y.optString("day");
            if (xd.isEmpty() != yd.isEmpty()) return xd.isEmpty() ? 1 : -1;
            int compare = xd.compareTo(yd);
            return compare != 0 ? compare : Integer.compare(x.optInt("minutes", 1440), y.optInt("minutes", 1440));
        });
        for (int i : order) addRow(tasks.optJSONObject(i), i);
        if (list.getChildCount() == 0) {
            TextView empty = text("هنوز کاری ثبت نشده", 17, GRAY);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(65), 0, 0);
            list.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
    }
    private void addRow(JSONObject task, int index) {
        boolean done = task.optBoolean("done");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(62));
        row.setPadding(0, dp(5), 0, dp(5));
        LinearLayout details = column();
        details.setPaddingRelative(dp(8), 0, dp(4), 0);
        TextView name = text(task.optString("name"), 17, done ? GRAY : DARK);
        name.setGravity(Gravity.START);
        if (done) name.setPaintFlags(name.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        details.addView(name);
        Date due = parseDay(task.optString("day"));
        int minutes = task.optInt("minutes", -1);
        String stamp = due == null ? "" : persian(due);
        if (minutes >= 0) stamp += (stamp.isEmpty() ? "" : " · ") + clock(minutes);
        if (!stamp.isEmpty()) details.addView(text(stamp, 13, GRAY));
        row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        CheckBox check = new CheckBox(this);
        check.setButtonTintList(new ColorStateList(new int[][]{
                {android.R.attr.state_checked}, {}}, new int[]{GREEN, GRAY}));
        check.setContentDescription("وضعیت «" + task.optString("name") + "»");
        check.setChecked(done);
        row.addView(check, new LinearLayout.LayoutParams(dp(48), dp(48)));
        check.setOnCheckedChangeListener((button, checked) -> {
            try { task.put("done", checked); save(); ReminderReceiver.sync(this, task); render(); }
            catch (JSONException e) { showError(); }
        });
        View.OnLongClickListener delete = v -> {
            new AlertDialog.Builder(this).setTitle("حذف تسک؟").setMessage(task.optString("name"))
                .setNegativeButton("انصراف", null).setPositiveButton("حذف", (d, w) -> {
                    tasks.remove(index); save(); ReminderReceiver.cancel(this, task); render();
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
        final Date[] due = {null};
        final int[] minutes = {-1};
        CheckBox first = new CheckBox(this);
        first.setText("یادآوری در زمان کار");
        Spinner second = new Spinner(this);
        String[] choices = {"بدون یادآوری دوم", "یک روز قبل", "یک ساعت قبل", "یک ربع قبل"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        second.setAdapter(adapter);
        Runnable refresh = () -> {
            boolean ready = due[0] != null && minutes[0] >= 0;
            first.setEnabled(ready);
            second.setEnabled(ready);
            if (!ready) { first.setChecked(false); second.setSelection(0); }
        };
        Button date = new Button(this);
        date.setText("انتخاب تاریخ (اختیاری)");
        date.setTextColor(BLUE);
        date.setOnClickListener(v -> pickDate(due[0] == null ? new Date() : due[0], picked -> {
            due[0] = picked; date.setText(persian(picked)); refresh.run();
        }));
        Button time = new Button(this);
        time.setText("انتخاب ساعت (اختیاری)");
        time.setTextColor(BLUE);
        time.setOnClickListener(v -> pickTime(minutes[0], value -> {
            minutes[0] = value; time.setText(clock(value)); refresh.run();
        }));
        Button clear = new Button(this, null, android.R.attr.borderlessButtonStyle);
        clear.setText("پاک کردن تاریخ و ساعت");
        clear.setOnClickListener(v -> {
            due[0] = null; minutes[0] = -1;
            date.setText("انتخاب تاریخ (اختیاری)"); time.setText("انتخاب ساعت (اختیاری)"); refresh.run();
        });
        body.addView(date); body.addView(time); body.addView(clear);
        body.addView(text("برای یادآوری، تاریخ و ساعت را مشخص کن.", 13, GRAY));
        body.addView(first); body.addView(second);
        refresh.run();
        ScrollView form = new ScrollView(this);
        form.addView(body);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("افزودن کار جدید")
                .setView(form).setNegativeButton("انصراف", null)
                .setPositiveButton("افزودن", null).create();
        dialog.setOnShowListener(d -> {
            dialog.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) { input.setError("نام تسک را بنویس"); return; }
                try {
                    int advance = new int[]{0, 1440, 60, 15}[second.getSelectedItemPosition()];
                    JSONObject task = new JSONObject().put("name", name).put("id", UUID.randomUUID().toString())
                            .put("done", false).put("first", first.isChecked()).put("advance", advance);
                    if (due[0] != null) task.put("day", day(due[0]));
                    if (minutes[0] >= 0) task.put("minutes", minutes[0]);
                    tasks.put(task);
                    save(); ReminderReceiver.sync(this, task); render(); dialog.dismiss();
                    if (first.isChecked() || advance > 0) {
                        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                                != android.content.pm.PackageManager.PERMISSION_GRANTED)
                            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
                    }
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
    private interface TimeChoice { void accept(int minutes); }
    private void pickTime(int value, TimeChoice choice) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int start = value >= 0 ? value : now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE);
        LinearLayout fields = column();
        fields.setPadding(dp(24), 0, dp(24), 0);
        EditText hour = timeField("ساعت (۰ تا ۲۳)", start / 60);
        EditText minute = timeField("دقیقه (۰ تا ۵۹)", start % 60);
        hour.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        minute.setImeOptions(EditorInfo.IME_ACTION_DONE);
        fields.addView(text("ساعت", 14, GRAY)); fields.addView(hour);
        fields.addView(text("دقیقه", 14, GRAY)); fields.addView(minute);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("انتخاب ساعت")
                .setView(fields).setNegativeButton("انصراف", null).setPositiveButton("انتخاب", null).create();
        dialog.setOnShowListener(d -> {
            dialog.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int h = number(hour), m = number(minute);
                if (h < 0 || h > 23) { hour.setError("ساعت باید بین ۰ و ۲۳ باشد"); return; }
                if (m < 0 || m > 59) { minute.setError("دقیقه باید بین ۰ و ۵۹ باشد"); return; }
                choice.accept(h * 60 + m); dialog.dismiss();
            });
        });
        dialog.show();
    }
    private EditText timeField(String hint, int value) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setSelectAllOnFocus(true);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});
        field.setHint(hint);
        field.setText(String.format(Locale.US, "%02d", value));
        return field;
    }
    private int number(EditText field) {
        try { return Integer.parseInt(field.getText().toString()); }
        catch (NumberFormatException e) { return -1; }
    }
}
