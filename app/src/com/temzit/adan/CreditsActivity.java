package com.temzit.adan;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class CreditsActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context base) { super.attachBaseContext(L.wrap(base)); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui ui = new Ui(this);
        ui.rtl(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(ui.bg);
        LinearLayout root = ui.vbox();
        root.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(30));

        root.addView(ui.tv(L.t(CreditsActivity.this, "الشكر والتراخيص"), 22, ui.text, true));
        String t = L.t(CreditsActivity.this, "الصوت: تسجيل صاحب التطبيق (الله أكبر)، مضمّن داخل التطبيق.\n\n")
                + L.t(CreditsActivity.this, "الصورة الافتراضية لبطاقة الصلاة القادمة: مسجد الحسن الثاني بالدار البيضاء (عبر TripAdvisor).\n\n")
                + L.t(CreditsActivity.this, "المدن: الإحداثيات والارتفاعات مأخوذة جزئياً من GeoNames (https://www.geonames.org) ترخيص CC BY 4.0.\n\n")
                + L.t(CreditsActivity.this, "طريقة الحساب: مشتقة من جداول وزارة الأوقاف والشؤون الإسلامية المنشورة على habous.gov.ma ومعايَرة عليها (الفجر 19.1°، العشاء 17°، الظهر +5 دقائق، تصحيح الارتفاع للشروق والمغرب). هذا التطبيق غير تابع للوزارة، وقد يختلف عن الجدول الرسمي بدقيقة. ارجع إلى جدول مدينتك الرسمي عند الشك.");
        TextView tv = ui.tv(t, 14, ui.text, false);
        tv.setLineSpacing(0, 1.25f);
        tv.setPadding(0, ui.dp(12), 0, 0);
        tv.setTextIsSelectable(true);
        root.addView(tv);
        setContentView(ui.page(this,root,3));
    }
}
