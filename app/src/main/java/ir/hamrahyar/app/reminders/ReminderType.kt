package ir.hamrahyar.app.reminders

/**
 * User-selected reminder intent. Keys are persisted locally; labels are shown in Persian.
 * These reminders prompt the user to check an item manually; they do not read private inboxes.
 */
enum class ReminderType(val key: String, val label: String, val notificationMessage: String) {
    GENERAL("general", "یادآوری عمومی", "زمان انجام یادآوری ثبت‌شده رسیده است."),
    WORK_MEETING("work_meeting", "جلسه کاری", "زمان جلسه کاری رسیده است؛ زمان و جزئیات جلسه را بررسی کن."),
    PERSONAL_MEETING("personal_meeting", "قرار و ملاقات شخصی", "زمان قرار ثبت‌شده رسیده است."),
    ONLINE_MEETING("online_meeting", "جلسه آنلاین", "زمان ورود به جلسه آنلاین رسیده است؛ پیوند جلسه را باز کن."),
    DOCTOR("doctor", "نوبت پزشک", "زمان نوبت پزشک رسیده است؛ مدارک و اطلاعات لازم را همراه داشته باش."),
    SPECIALIST("specialist", "نوبت پزشک متخصص", "زمان مراجعه به پزشک متخصص رسیده است."),
    DENTIST("dentist", "دندان‌پزشکی", "زمان مراجعه دندان‌پزشکی رسیده است."),
    LAB("lab", "آزمایش و تصویربرداری", "زمان مراجعه برای آزمایش یا تصویربرداری رسیده است."),
    IMAGING("imaging", "رادیولوژی و تصویربرداری", "زمان مراجعه برای تصویربرداری رسیده است؛ مدارک و آمادگی لازم را بررسی کن."),
    VACCINATION("vaccination", "واکسن و ایمن‌سازی", "زمان واکسن یا نوبت ایمن‌سازی رسیده است."),
    MEDICINE("medicine", "دارو و مراقبت", "زمان یادآوری دارو یا مراقبت ثبت‌شده رسیده است."),
    PRESCRIPTION_REFILL("prescription_refill", "تمدید نسخه و تهیه دارو", "زمان بررسی نسخه یا تهیه مجدد دارو رسیده است."),
    SMS("sms", "بررسی پیامک", "پیامک‌های جدید و پیام‌های مهم را بررسی کن."),
    EMAIL("email", "بررسی ایمیل", "صندوق ایمیل و پیام‌های مهم را بررسی کن."),
    WEBSITE("website", "بررسی سایت یا سامانه", "سایت یا سامانه موردنظر را باز کن و وضعیت را بررسی کن."),
    PHONE("phone", "تماس تلفنی", "زمان تماس تلفنی یا پیگیری تماس رسیده است."),
    FOLLOW_UP("follow_up", "پیگیری درخواست", "وضعیت درخواست یا پرونده ثبت‌شده را پیگیری کن."),
    PAYMENT("payment", "پرداخت قبض یا قسط", "موعد پرداخت ثبت‌شده رسیده است؛ مبلغ و شناسه پرداخت را بررسی کن."),
    INSTALLMENT("installment", "قسط و بدهی", "موعد قسط ثبت‌شده رسیده است؛ مبلغ و جزئیات پرداخت را بررسی کن."),
    RENT("rent", "پرداخت اجاره و شارژ", "موعد پرداخت اجاره یا شارژ رسیده است."),
    INSURANCE("insurance", "بیمه و تمدید پوشش", "زمان بررسی یا تمدید بیمه رسیده است."),
    TAX("tax", "مالیات و عوارض", "موعد پیگیری یا پرداخت مالیات و عوارض رسیده است."),
    PERIOD("period", "یادآوری چرخه قاعدگی", "یادآوری شخصی شما رسیده است."),
    CUSTOM_NOTE("custom_note", "یادداشت و یادآور دلخواه", "زمان یادآوری یادداشت ثبت‌شده رسیده است."),
    DOCUMENT("document", "تمدید یا تحویل مدرک", "موعد بررسی، تحویل یا تمدید مدرک رسیده است."),
    VEHICLE("vehicle", "سرویس خودرو", "زمان سرویس یا بررسی خودروی ثبت‌شده رسیده است."),
    STUDY("study", "درس و مهلت تحویل", "زمان مطالعه، آزمون یا تحویل کار رسیده است."),
    CLASS("class", "کلاس و دوره آموزشی", "زمان شروع کلاس یا دوره آموزشی رسیده است."),
    EXAM("exam", "امتحان و آزمون", "زمان امتحان یا آزمون ثبت‌شده رسیده است."),
    DEADLINE("deadline", "مهلت نهایی و تحویل کار", "مهلت نهایی ثبت‌شده نزدیک است؛ وضعیت کار را بررسی کن."),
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


/** Context-aware prompts for the shared life-reminder form. */
val ReminderType.detailsFieldLabel: String
    get() = when (this) {
        ReminderType.PERIOD -> "یادداشت خصوصی (اختیاری)"
        ReminderType.INSTALLMENT -> "جزئیات قسط، شناسه یا توضیح پرداخت"
        ReminderType.CUSTOM_NOTE -> "متن یادداشت دلخواه"
        ReminderType.DOCTOR, ReminderType.SPECIALIST -> "پزشک، تخصص، نشانی، تلفن و مدارک"
        ReminderType.DENTIST -> "نام مرکز، نشانی، تلفن و نکات مراجعه"
        ReminderType.LAB -> "نام آزمایشگاه، نشانی و آمادگی لازم"
        ReminderType.IMAGING -> "مرکز تصویربرداری، نشانی و آمادگی لازم"
        ReminderType.VACCINATION -> "مرکز، نوع واکسن و اطلاعات نوبت"
        ReminderType.PRESCRIPTION_REFILL, ReminderType.MEDICINE -> "نام دارو، دوز طبق نسخه و جزئیات تهیه"
        ReminderType.ONLINE_MEETING -> "پیوند جلسه، دستورجلسه و اطلاعات ورود"
        ReminderType.WORK_MEETING, ReminderType.PERSONAL_MEETING, ReminderType.INTERVIEW ->
            "مکان یا پیوند، افراد، موضوع و دستورجلسه"
        ReminderType.PAYMENT, ReminderType.RENT, ReminderType.INSURANCE, ReminderType.TAX ->
            "شناسه پرداخت، گیرنده، روش پرداخت و توضیحات"
        ReminderType.PHONE -> "شماره تماس، نام مخاطب و موضوع گفتگو"
        ReminderType.SMS, ReminderType.EMAIL -> "مخاطب، موضوع پیام و نکات پیگیری"
        ReminderType.DOCUMENT -> "نام مدرک، مرجع، مدارک موردنیاز و نشانی"
        ReminderType.VEHICLE -> "خودرو، کیلومتر، تعمیرگاه و سرویس موردنیاز"
        ReminderType.CLASS, ReminderType.EXAM, ReminderType.STUDY ->
            "نام درس یا دوره، محل/پیوند و وسایل موردنیاز"
        ReminderType.DEADLINE -> "شرح خروجی، مسئول، محل تحویل و چک‌لیست"
        ReminderType.TRAVEL -> "مقصد، وسیله، شماره رزرو و اطلاعات حرکت"
        ReminderType.DELIVERY -> "فروشگاه، کد رهگیری و اطلاعات تحویل"
        ReminderType.FOLLOW_UP, ReminderType.RESULT, ReminderType.WEBSITE ->
            "شماره پرونده/درخواست، نشانی سامانه و گام بعدی"
        ReminderType.BIRTHDAY -> "نام شخص، مناسبت و ایده هدیه"
        ReminderType.SUBSCRIPTION -> "نام سرویس، شناسه اشتراک و روش تمدید"
        ReminderType.HOME_MAINTENANCE -> "نشانی، تعمیرکار و شرح کار"
        ReminderType.GENERAL -> "توضیحات، نشانی یا جزئیات"
    }

val ReminderType.detailsGuidance: String
    get() = when (this) {
        ReminderType.DOCTOR, ReminderType.SPECIALIST ->
            "برای مراجعه کامل‌تر، نام پزشک و تخصص، نشانی و تلفن مرکز و مدارک یا نتایج قبلی را یادداشت کن."
        ReminderType.DENTIST, ReminderType.LAB, ReminderType.IMAGING, ReminderType.VACCINATION ->
            "نام مرکز، نشانی، شماره تماس و هر دستور آمادگی اعلام‌شده از سوی مرکز را ثبت کن."
        ReminderType.ONLINE_MEETING ->
            "پیوند ورود و رمز جلسه را فقط در صورت نیاز و با توجه به حریم خصوصی ثبت کن؛ دستورجلسه را هم بنویس."
        ReminderType.WORK_MEETING, ReminderType.PERSONAL_MEETING, ReminderType.INTERVIEW ->
            "محل یا لینک، نام افراد و موضوع‌های مهم گفتگو را ثبت کن."
        ReminderType.PAYMENT, ReminderType.INSTALLMENT, ReminderType.RENT,
        ReminderType.INSURANCE, ReminderType.TAX ->
            "مبلغ را در فیلد مبلغ وارد کن؛ شناسه، گیرنده و روش پرداخت را می‌توانی اینجا بنویسی."
        ReminderType.PERIOD ->
            "تاریخ دوره بعد را دستی تعیین کن؛ همراه‌یار چرخه را پیش‌بینی نمی‌کند و متن اعلان عمومی می‌ماند."
        ReminderType.CUSTOM_NOTE ->
            "هر متن، نشانی یا کاری را بنویس و زمان دلخواه هشدار را تعیین کن."
        else -> ""
    }

val ReminderType.amountFieldLabel: String
    get() = when (this) {
        ReminderType.INSTALLMENT -> "مبلغ قسط به تومان (اختیاری)"
        ReminderType.RENT -> "مبلغ اجاره یا شارژ به تومان (اختیاری)"
        ReminderType.PAYMENT -> "مبلغ پرداخت به تومان (اختیاری)"
        ReminderType.INSURANCE -> "مبلغ حق بیمه به تومان (اختیاری)"
        ReminderType.TAX -> "مبلغ مالیات یا عوارض به تومان (اختیاری)"
        else -> "مبلغ به تومان (اختیاری)"
    }
