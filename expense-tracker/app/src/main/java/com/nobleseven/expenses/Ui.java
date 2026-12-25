package com.nobleseven.expenses;

import android.animation.AnimatorInflater;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.AnimationUtils;
import android.view.animation.Interpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Building blocks shared by every screen: text, buttons, icons and rounded shapes. */
class Ui {
    static final int REGULAR = R.font.archivo_regular, BOLD = R.font.archivo_bold, DISPLAY = R.font.archivo_display;
    final Context c;
    final Interpolator easeOut;

    Ui(Context c) {
        this.c = c;
        easeOut = AnimationUtils.loadInterpolator(c, R.interpolator.ease_out);
    }

    int dp(float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }
    int color(int id) { return c.getColor(id); }

    static int categoryColor(String category) {
        switch (category) {
            case Alert.C1: return R.color.c1;
            case Alert.KFC: return R.color.kfc;
            case Alert.FUEL: return R.color.fuel;
            case Alert.GYM: return R.color.gym;
            case Alert.SUBSCRIPTIONS: return R.color.subscriptions;
            default: return R.color.other;
        }
    }

    static int categoryIcon(String category) {
        switch (category) {
            case Alert.C1: return R.drawable.cat_c1;
            case Alert.KFC: return R.drawable.cat_kfc;
            case Alert.FUEL: return R.drawable.cat_fuel;
            case Alert.GYM: return R.drawable.cat_gym;
            case Alert.SUBSCRIPTIONS: return R.drawable.cat_subscriptions;
            case Alert.TRANSFER: return R.drawable.ic_transfer;
            case Alert.IGNORED: return R.drawable.ic_block;
            case Alert.ASK: return R.drawable.ic_alerts;
            default: return R.drawable.cat_other;
        }
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** Layout parameters that share a row's spare width. */
    static LinearLayout.LayoutParams stretch() { return new LinearLayout.LayoutParams(0, -2, 1); }

    LinearLayout.LayoutParams topMargin(int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(margin);
        return p;
    }

    /** colorValue is a colour, not a resource id. */
    TextView text(String s, float size, int colorValue, int font) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(colorValue);
        t.setTypeface(c.getResources().getFont(font));
        t.setFontFeatureSettings("tnum"); // digits line up in columns
        if (size <= 16) t.setLineSpacing(dp(3), 1);
        return t;
    }

    TextView body(String s) { return text(s, 15, color(R.color.ink), REGULAR); }
    TextView small(String s) { return text(s, 13.5f, color(R.color.grey), REGULAR); }
    TextView heading(String s) {
        TextView t = text(s, 20, color(R.color.ink), BOLD);
        if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        return t;
    }

    GradientDrawable shape(int colorValue, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colorValue);
        g.setCornerRadius(dp(radius));
        return g;
    }

    /** Makes a view tappable, with a ripple that stays inside its rounded shape. */
    void tappable(View v, int colorValue, float radius, View.OnClickListener onClick) {
        int ripple = (color(R.color.grey) & 0xFFFFFF) | 0x33000000;
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), shape(colorValue, radius), shape(-1, radius)));
        v.setOnClickListener(onClick);
        v.setClickable(true);
        v.setFocusable(true);
        v.setStateListAnimator(AnimatorInflater.loadStateListAnimator(c, R.animator.press));
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName()); // a screen reader then says "button"
            }
        });
    }

    /** Shows new content with a short fade instead of a jump. */
    void fadeIn(View v) {
        v.setAlpha(0);
        v.animate().alpha(1).setDuration(150).setInterpolator(easeOut);
    }

    /** For a title row that ends in an icon button: the icon lines up with the edge, and the button keeps its full size. */
    LinearLayout.LayoutParams toEdge() {
        LinearLayout.LayoutParams p = topMargin(0);
        p.setMarginEnd(-dp(12));
        return p;
    }

    ImageView icon(int drawable, int colorValue, int size) {
        ImageView i = new ImageView(c);
        i.setImageResource(drawable);
        i.setImageTintList(ColorStateList.valueOf(colorValue));
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return i;
    }

    /** A category's icon in white on its own colour. Categories I added show their first letter. */
    View badge(String category) {
        if (categoryIcon(category) == R.drawable.cat_other && !category.equals(Alert.OTHER)) {
            TextView t = text(category.substring(0, category.offsetByCodePoints(0, 1)).toUpperCase(), 19, 0xFFFFFFFF, BOLD);
            t.setGravity(Gravity.CENTER);
            t.setBackground(shape(color(R.color.other), 12));
            t.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
            return t;
        }
        ImageView i = icon(categoryIcon(category), 0xFFFFFFFF, 40);
        i.setPadding(dp(9), dp(9), dp(9), dp(9));
        i.setBackground(shape(color(categoryColor(category)), 12));
        return i;
    }

    ImageView iconButton(int drawable, String description, int colorValue, View.OnClickListener onClick) {
        ImageView i = icon(drawable, colorValue, 48);
        i.setPadding(dp(12), dp(12), dp(12), dp(12));
        i.setContentDescription(description);
        tappable(i, 0, 24, onClick);
        return i;
    }

    /** The one main action on a screen. */
    TextView primary(String label, View.OnClickListener onClick) {
        return button(label, 0xFFFFFFFF, color(R.color.action), onClick);
    }

    TextView secondary(String label, View.OnClickListener onClick) {
        return button(label, color(R.color.ink), color(R.color.track), onClick);
    }

    TextView button(String label, int textColor, int fill, View.OnClickListener onClick) {
        TextView t = text(label, 16, textColor, BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(52));
        t.setPadding(dp(18), dp(8), dp(18), dp(8));
        tappable(t, fill, 26, onClick);
        t.setLayoutParams(topMargin(10));
        return t;
    }

    /** A line in a menu: an icon, a name and what it is for. */
    View menuItem(int drawable, String name, String about, View.OnClickListener onClick) {
        LinearLayout row = row();
        row.setPadding(dp(8), dp(10), dp(8), dp(10));
        row.setMinimumHeight(dp(60));
        row.addView(icon(drawable, color(R.color.ink), 24));
        LinearLayout words = column();
        words.setPadding(dp(16), 0, 0, 0);
        words.addView(text(name, 16, color(R.color.ink), BOLD));
        if (!about.isEmpty()) words.addView(small(about));
        row.addView(words, stretch());
        tappable(row, 0, 14, onClick);
        return row;
    }

    /** A labelled text box. The label stays visible while typing. */
    EditText field(LinearLayout box, String label, String value, int type) {
        TextView name = text(label, 13.5f, color(R.color.grey), BOLD);
        box.addView(name, topMargin(12));
        EditText f = new EditText(c);
        f.setId(View.generateViewId());
        f.setTag(label);
        name.setLabelFor(f.getId());
        f.setInputType(type);
        f.setText(value);
        f.setTextSize(17);
        f.setTextColor(color(R.color.ink));
        f.setTypeface(c.getResources().getFont(REGULAR));
        f.setMinHeight(dp(50));
        f.setPadding(dp(14), dp(10), dp(14), dp(10));
        f.setBackground(shape(color(R.color.page), 12));
        GradientDrawable focused = shape(color(R.color.page), 12);
        focused.setStroke(dp(2), color(R.color.c1));
        f.setOnFocusChangeListener((v, has) -> v.setBackground(has ? focused : shape(color(R.color.page), 12)));
        box.addView(f, topMargin(4));
        return f;
    }

    static final int MONEY = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
}
