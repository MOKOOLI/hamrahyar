package ir.hamrahyar.app.reminders

/**
 * User-selected reminder intent. Keys are persisted locally; labels are shown in Persian.
 * These reminders prompt the user to check an item manually; they do not read private inboxes.
 */
enum class ReminderType(val key: String, val label: String, val notificationMessage: String) {
    GENERAL("general", "یادآوری عمومی", "زمان انجام یادآوری ثبت‌شده رسیده است."),
    WORK_MEETING("work_meeting", "جلسه کاری", "زمان جلسه کاری رسیده است؛ زمان و جزئیات جلسه را بررسی کن."),
    ONLINE_MEETING("online_meeting", "جلسه آنلاین", "زمان ورود به جلسه آنلاین رسیده است؛ پیوند جلسه را باز کن."),
    DOCTOR("doctor", "نوبت پزشک", "زمان نوبت پزشک رسیده است؛ مدارک و اطلاعات لازم را همراه داشته باش."),
    LAB("lab", "آزمایش و تصویربرداری", "زمان مراجعه برای آزمایش یا تصویربرداری رسیده است."),
    MEDICINE("medicine", "دارو و مراقبت", "زمان یادآوری دارو یا مراقبت ثبت‌شده رسیده است."),
    SMS("sms", "بررسی پیامک", "پیامک‌های جدید و پیام‌های مهم را بررسی کن."),
    EMAIL("email", "بررسی ایمیل", "صندوق ایمیل و پیام‌های مهم را بررسی کن."),
    WEBSITE("website", "بررسی سایت یا سامانه", "سایت یا سامانه موردنظر را باز کن و وضعیت را بررسی کن."),
    PHONE("phone", "تماس تلفنی", "زمان تماس تلفنی یا پیگیری تماس رسیده است."),
    FOLLOW_UP("follow_up", "پیگیری درخواست", "وضعیت درخواست یا پرونده ثبت‌شده را پیگیری کن."),
    PAYMENT("payment", "پرداخت قبض یا قسط", "موعد پرداخت ثبت‌شده رسیده است؛ مبلغ و شناسه پرداخت را بررسی کن."),
    INSTALLMENT("installment", "قسط و بدهی", "موعد قسط ثبت‌شده رسیده است؛ مبلغ و جزئیات پرداخت را بررسی کن."),
    PERIOD("period", "یادآوری چرخه قاعدگی", "یادآوری شخصی شما رسیده است."),
    CUSTOM_NOTE("custom_note", "یادداشت و یادآور دلخواه", "زمان یادآوری یادداشت ثبت‌شده رسیده است."),
    DOCUMENT("document", "تمدید یا تحویل مدرک", "موعد بررسی، تحویل یا تمدید مدرک رسیده است."),
    VEHICLE("vehicle", "سرویس خودرو", "زمان سرویس یا بررسی خودروی ثبت‌شده رسیده است."),
    STUDY("study", "درس و مهلت تحویل", "زمان مطالعه، آزمون یا تحویل کار رسیده است."),
    TRAVEL("travel", "سفر و حرکت", "زمان برنامه سفر یا حرکت ثبت‌شده رسیده است."),
    RESULT("result", "بررسی نتیجه و پاسخ", "زمان بررسی نتیجه آزمون، درخواست یا پرونده رسیده است."),
    DELIVERY("delivery", "پیگیری سفارش و مرسوله", "وضعیت سفارش یا مرسوله را بررسی کن."),
    INTERVIEW("interview", "مصاحبه و جلسه استخدام", "زمان مصاحبه یا جلسه استخدام رسیده است."),
    BIRTHDAY("birthday", "تولد و مناسبت", "مناسبت ثبت‌شده نزدیک است؛ برای آن آماده شو."),
    SUBSCRIPTION("subscription", "تمدید اشتراک و خدمات", "زمان بررسی یا تمدید اشتراک و خدمات رسیده است."),
    HOME_MAINTENANCE("home_maintenance", "رسیدگی به خانه", "زمان رسیدگی یا تعمیرات خانه رسیده است.");

    companion object {
        val all: List<ReminderType> = entries.toList()
        fun fromKey(key: String?): ReminderType =
            entries.firstOrNull { it.key == key } ?: GENERAL
    }
}
