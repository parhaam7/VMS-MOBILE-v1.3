# پروندهٔ دیباگ پخش زندهٔ VMS و راهنمای انتقال به اندروید موبایل

تاریخ آزمون ۷ دسامبر ۲۰۲۶ به وقت تهران. مخاطب سند تیم توسعهٔ موبایل و Google AI Studio است. دامنهٔ بررسی پخش زندهٔ Android TV، چیدمان `Dide Negar Main`، مقایسه با پنل وب و انتقال درس‌های فنی به نسخهٔ موبایل است.

## ۱. نتیجهٔ آزمون

در نسخهٔ آزمایشی نهایی، پنج دوربین در دسترس چیدمان ۲×۳ روی تلویزیون هم‌زمان با RTSP/TCP پخش شدند. پس از اولین فریم، حدود ۳۰۵ ثانیه برای هیچ‌کدام خطای پخش یا اتصال مجدد ثبت نشد. چهار استریم فرعی H.264 با LibVLC نرم‌افزاری پخش شدند و Media3 دیکودر سخت‌افزاری را برای استریم ۱۰۸۰p راه‌پله استفاده کرد. شمارندهٔ فریم چهار استریم نرم‌افزاری و تغییر تصویر هر پنج کاشی بررسی شد. هر ۹ تست پروژه نیز پاس شد.

استریم ششم، `Exterior · Camera 01`، از سمت Zagros در دسترس نبود. هر دو پروفایل به یک دوربین در `192.168.2.60:554` می‌رسند و Zagros در اتصال به آن `no route to host` گزارش کرد. همان استریم در مرورگر هم تصویر نداد. پخش شش استریم سالم و آزمون روی گوشی اندرویدی هنوز دادهٔ تجربی ندارند.

| مورد | مقدار ثبت‌شده |
|---|---|
| تلویزیون | MediaTek `m7332`، Android 9 / API 28، `armeabi-v7a,armeabi`، چهار هسته، حدود ۱٫۳ GiB RAM |
| آدرس ADB | `192.168.2.78:5555` در مراحل اولیه، `192.168.2.77:5555` در نصب و تأیید نهایی. آدرس `.78` در بعضی تلاش‌ها `No route to host` داد |
| بستهٔ اصلی | `com.aistudio.vmstv.qkxmpz`، `versionName=1.0`، `versionCode=1`، ورودی `com.example.MainActivity` |
| بستهٔ آزمایشی | `com.aistudio.vmstv.qkxmpz.webrtctest`، شناسهٔ جدا برای نصب کنار نسخهٔ اصلی، نام لانچر `VMS TV WebRTC Test` |
| APK نهایی | `VMS-TV-Live-Stability-Test.apk`، حدود ۲۶۸ MiB، `minSdk=24`، `targetSdk=36`، چهار ABI |
| SHA-256 نهایی | `15b76dc55f33f442924f5872c2722cab9cef00902d5727dd0cadcbf245ebd38a`، برابر با هش `base.apk` نصب‌شده |
| سورس مرجع | ریپازیتوری Android/Kotlin/Compose، commit مبنا `455c17aefeb7f2309f19f9470310510e8e1c4ee2`، اصلاحات دیباگ در checkout محلی |

ریپازیتوری GitHub منبع مبناست. اصلاحات این پرونده در `work/vms-tv-1.3` به‌صورت تغییرات محلی هستند. ضمیمهٔ این سند برای AI Studio شامل قراردادها، نتایج، نمونهٔ کد و پرامپت اجراست. [ریپازیتوری مبنا](https://github.com/parhaam7/VMS-TV---1.3) · [APK نهایی](VMS-TV-Live-Stability-Test.apk)

## ۲. مسیر بازتولید و تشخیص

۱. نسخهٔ اولیهٔ `VMS-TV-1.3.apk` با ADB نصب و `MainActivity` روی تلویزیون باز شد. نصب از فهرست بسته‌ها و در ادامه با مقایسهٔ هش `base.apk` تأیید شد. برچسب `1.3` نام فایل بود و Manifest همان `1.0 / 1` را گزارش می‌کرد. در مقطعی صفحهٔ Settings یا Login در پیش‌زمینه بود. با `uiautomator` و `screencap` صفحهٔ واقعی بررسی و بعد از ورود، چیدمان هدف باز شد. اجرای Activity به‌تنهایی تأیید ورود یا پخش محسوب نشد.

۲. در `Dide Negar Main`، بعضی کاشی‌ها `OFFLINE`، برخی در حال اتصال و بعضی روی HLS یا MP4 بودند. `Modiriat Corridor` در شبکه آفلاین بود و در Solo با Main و وضوح ۱۹۲۰×۱۰۸۰ تصویر داد. بازگشت به شبکه خطا را دوباره تولید کرد. `logcat` برای استریم فرعی ۶۴۰×۴۸۰ خطاهای `InsufficientResources(0x80001000)`، `Failed to initialize OMX.MS.AVC.Decoder`، `DecoderInitializationException` و خطای `MediaCodecVideoRenderer` ثبت کرد. `dumpsys media.resource_manager` رویدادهای `reclaimResource` و خروج دیکودرها را نشان داد. تغییر پروتکل بعد از کمبود منابع دوباره درخواست همان دیکودر AVC را ایجاد می‌کرد.

۳. فایل‌های `/vendor/etc/media_codecs*.xml` بررسی شدند. `OMX.MS.AVC.Decoder` سقف اسمی دو نمونه داشت. ثبت `OMX.google.h264.decoder` در فایل Google که MediaTek وارد کرده بود کامنت شده بود. وجود فایل کتابخانهٔ نرم‌افزاری روی دستگاه برای قابل‌انتخاب بودن از MediaCodec کافی نبود. آزمایش `setEnableDecoderFallback(true)` و اولویت دادن به `softwareOnly` در `MediaCodecSelector` همچنان به `OMX.MS.AVC.Decoder` رسید و خطاهای `ERROR_CODE_DECODER_INIT_FAILED` / `ERROR_CODE_DECODING_FAILED` ادامه داشت. در آزمون دو کاشی سخت‌افزاری، North و Stairwell به‌نوبت شکست می‌خوردند. برای این مدل، ظرفیت پایدار مشاهده‌شده در ترکیب آزمون یک دیکودر سخت‌افزاری بود. مقدار `getMaxSupportedInstances()` سقف تخمینی وابسته به منابع جاری است. [مستند Android دربارهٔ سقف دیکودر](https://developer.android.com/reference/android/media/MediaCodecInfo.CodecCapabilities#getMaxSupportedInstances())

۴. تست RTSP سه شاهد مستقل داشت. VLC نصب‌شده روی تلویزیون، استریم فرعی Corridor را مستقیماً پخش کرد و `Received first picture` در وضوح ۶۴۰×۴۸۰ ثبت شد. Media3 روی URL فیلترشده‌ی همان خانواده در `SETUP` پاسخ `400` گرفت. پروب مستقیم RTSP/TCP از رایانه روی پنج منبع سالم با URL بدون query از `OPTIONS → DESCRIBE → SETUP → PLAY` عبور کرد و RTP interleaved واقعی دریافت کرد. در بازتولید ساخت URL ترک به روش Media3، `SETUP 400` برای همان منابع برگشت. بعد از اصلاح URL، فریم مستقیم RTSP برای Main Workspace و Open Space North در تست‌های grid و Stairwell در Solo در لاگ ثبت شد. در همان مرحله، سقف دیکودر هنوز مانع پخش پایدار همهٔ کاشی‌ها بود.

۵. WebRTC در Chrome دسکتاپ با همان شش ورودی بررسی شد. در آزمون حدود ۱۵ ثانیه‌ای، مقادیر `framesDecoded` به ترتیب جدول دوربین‌ها `237 / 329 / 256 / 345 / 387 / 0` بود. پنج اتصال ICE فعال بودند و H.264 فریم می‌داد. Chrome روی خود تلویزیون به‌دلیل `NET::ERR_CERT_AUTHORITY_INVALID` قبل از پخش متوقف شد. WebView تلویزیون `66.0.3359.158` گزارش شد. نسخهٔ native داخل APK با TLS خود اپ از این مرحله عبور کرد. برای نمونه `dn-98` ابتدا ۱ فریم و در تلاش دیگر ۶۳ فریم ارائه کرد و سپس `Video stalled` ثبت شد. `dn-94` نیز در نمونه‌ای ۴ فریم ارائه کرد و سه دوربین دیگر در چرخهٔ اولیه `No video frame` دادند. نام دیکودر WebRTC همان `OMX.MS.AVC.Decoder` بود. WebRTC در این سخت‌افزار هم با ظرفیت دیکود H.264 روبه‌رو شد.

۶. پنل اصلی Vista VMS با نشست معتبر مرورگر باز شد. حالت مشاهده‌شده WebRTC و `Main Stream` بود. همهٔ کاشی‌های دارای دوربین در پنج چیدمان ذخیره‌شده تصویر دادند. «نظارتی شرکت» چهار، «نظارتی2» سه، «منتخب» چهار پس از نمونه‌گیری دوباره، «حسین» پنج و `asrftgyh` چهار کاشی فعال داشتند. در چیدمان «حسین» پنج استریم ۱۰۸۰p هم‌زمان پخش شدند. این چیدمان‌ها با چیدمان Android یکسان نبودند. در پروب جداگانهٔ Zagros با دقیقاً همان شش ورودی Android، پنج playhead تا حدود ۱۴۸ ثانیه جلو رفت و Exterior صفر ماند. موفقیت پخش روی رایانه شاهد سلامت منبع برای پنج دوربین بود و ظرفیت دیکود تلویزیون جداگانه اندازه‌گیری شد. [پنل VMS](https://vms.prod.didenegar.local/liveview) · [Zagros](https://zagros.prod.didenegar.local/)

۷. `GET /api/streams` در Zagros تعداد ۲۵ ورودی ثبت‌شده نشان داد. برای چیدمان مورد بررسی استریم ترکیبی یا پروفایل جایگزین فعال برای Exterior پیدا نشد. Stairwell فقط Main داشت. پنج ورودی سالم به‌صورت هم‌زمان در پروب حدود ۲۰ ثانیه‌ای HTTP fMP4 دادهٔ پیوسته فرستادند. فاصلهٔ بیشینهٔ مشاهده‌شده میان chunkها حدود ۰٫۰۸ تا ۰٫۱۴ ثانیه بود. Stairwell حدود ۴ Mbps و چهار Sub هر کدام حدود ۲ تا ۳٫۲ MB در ۲۰ ثانیه ارسال کردند. JPEG همین پنج ورودی معتبر بود. پاسخ بعضی endpointهای Exterior با HTTP 200 و بدنهٔ صفر بایت رسید. پاسخ RTSP `DESCRIBE 404` و خطای WebRTC سمت سرور مسیر دوربین را روشن کردند. در نمونهٔ MJPEG پیوسته برای North داده‌ای دریافت نشد. JPEG تک‌فریم ابزار بررسی یا poster باقی ماند.

۸. بعد از جایگزینی مسیر نرم‌افزاری با LibVLC، نسخهٔ اول روی `UnsupportedOperationException` در `AbstractList.add` و `LibVLC.java:76` افتاد. سازندهٔ LibVLC به فهرست گزینه‌ها مقدار اضافه می‌کند. تغییر `listOf(...)` به `arrayListOf(...)` مشکل ساخت موتور را برطرف کرد. هم‌زمان تخصیص سخت‌افزاری از دو به یک کاهش یافت و چهار Sub به دیکودر `avcodec` منتقل شدند. در اجراهای اولیه چهار کاشی به‌صورت گروهی stall کردند و دوباره برگشتند. محافظ صفحهٔ سازنده با `dumpsys window` در پیش‌زمینه دیده شد و این مشاهده نشان داد که روشن بودن پنل برای ادامهٔ دیده‌بانی کافی نیست. `keepScreenOn` در Live View اضافه شد و بعد از خروج مقدار قبلی View بازگردانده شد. اجرای بعدی با `mHoldScreenWindow` متعلق به اپ تثبیت شد. [مستند Android دربارهٔ روشن ماندن صفحه](https://developer.android.com/develop/background-work/background-tasks/awake/screen-on)

۹. در یکی از اجراهای Robolectric، فرایند Gradle Test Executor با کد ۱ خارج شد. بررسی bytecode نشان داد `LibVLC.loadLibraries()` در صورت شکست بارگذاری JNI ممکن است `System.exit(1)` اجرا کند. پیش‌بارگذاری `c++_shared`، `vlc` و `vlcjni` داخل مسیر قابل catch و محدود کردن فعال‌سازی LibVLC به سخت‌افزار `m7332` در این نسخه اضافه شد. خط `No service published for: media_metrics` هم در لاگ قبلی وجود داشت و به‌تنهایی علت خروج JVM را تعیین نمی‌کرد. اجرای نهایی `testDebugUnitTest` شامل ۷ تست Robolectric رگرسیون، ۱ تست نمونهٔ Robolectric و ۱ تست واحد نمونه بود. هر ۹ تست با صفر failure/error/skip پاس شدند.

## ۳. قرارداد استریم‌ها

چیدمان `l-didenegar-main` با `formationId=2x3` به ترتیب زیر پر می‌شود. UUID شناسهٔ ثبت‌شده در Zagros است. آدرس IP دوربین برای تشخیص منبع است و کلاینت معمولاً از gateway پخش می‌کند. این جدول وضعیت تاریخ آزمون را نشان می‌دهد.

| کاشی | دوربین | Main UUID | Sub UUID | پروفایل Grid آزموده‌شده |
|---|---|---|---|---|
| ۱ | `dn-94` Open Space North، `.94` | `066b2652-b4a7-11ef-bf0b-50ebf6ba5f1d` | `098a02ce-c2ab-11ef-b3ba-50ebf6ba5f1d` | Sub، ۷۰۴×۵۷۶، LibVLC |
| ۲ | `dn-95` Dev-Hall 2، `.95` | `24f2ba38-b49b-11ef-a3e2-50ebf6ba5f1d` | `45d7c03a-e2f5-11ef-88af-50ebf6ba5f1d` | Sub، ۷۰۴×۵۷۶، LibVLC |
| ۳ | `dn-98` Main Workspace، `.98` | `c45e0f06-b481-11ef-9c10-50ebf6ba5f1d` | `40cc75c4-b49a-11ef-b6e7-50ebf6ba5f1d` | Sub، ۷۰۴×۵۷۶، LibVLC |
| ۴ | `dn-96` Modiriat Corridor، `.96` | `d55982be-b499-11ef-a3a3-50ebf6ba5f1d` | `549ecb18-b604-11ef-8f83-50ebf6ba5f1d` | Sub، ۶۴۰×۴۸۰، LibVLC |
| ۵ | `dn-88` Building Stairwell، `.88` | `0e75e4b0-58e1-11f1-abf4-02420a000376` | ندارد | Main، ۱۹۲۰×۱۰۸۰، سخت‌افزاری |
| ۶ | `dn-60` Exterior · Camera 01، `.60` | `087816c6-9597-11f1-9231-02420a000210` | `5270bd20-98a1-11f1-8c5a-02420a000216` | Sub ثبت‌شده، پخش آفلاین در آزمون |

| کاربرد | قالب آدرس |
|---|---|
| RTSP/TCP نسخهٔ نهایی | `rtsp://zagros.prod.didenegar.local:8554/<uuid>` |
| fMP4 HLS در Media3 | `https://zagros.prod.didenegar.local/api/stream.m3u8?src=<uuid>&mp4=h264` |
| HTTP fMP4 در Media3 | `https://zagros.prod.didenegar.local/api/stream.mp4?src=<uuid>` |
| HTTP fMP4 در پروب سلامت | همان مسیر با `&mp4=h264` در اندازه‌گیری ۲۰ ثانیه‌ای |
| Poster | `https://zagros.prod.didenegar.local/api/frame.jpeg?src=<uuid>` |
| وضعیت تولیدکننده | `https://zagros.prod.didenegar.local/api/streams` |
| WebRTC native آزمایشی | `wss://zagros.prod.didenegar.local/api/ws?src=<uuid>` |
| مرورگر برای مقایسه | `https://zagros.prod.didenegar.local/stream.html?src=<uuid>&mode=webrtc` |

### چرا URL قدیمی RTSP شکست می‌خورد

طرح اولیهٔ M-DIS فیلتر `?video=h264` را برای حذف ترک‌های صوتی نامناسب، از جمله L16/8000 یا PCMA، پیشنهاد می‌کرد. `DESCRIBE 200` و SDP دارای ویدیو شواهد آن مرحله بودند. در Media3 `1.4.1`، `RtspMediaTrack.extractTrackUri` برای `a=control:trackID=0` مسیر را به URL جلسه اضافه می‌کند و query را نگه می‌دارد. در نتیجه `/<uuid>/trackID=0?video=h264` به `SETUP` می‌رسد. parser سرور go2rtc در مسیر بازتولید query را قبل از path بررسی می‌کند و تلاش می‌کند مقدار `h264` را شمارهٔ track بخواند. نتیجه `SETUP 400` است. `&audio=aac` هم از URL Media3 حذف شد. URL ساده و انتخاب ترک صدا داخل پلیر، مسیر پخش را برقرار کرد. رفتار VLC با همان فیلتر به‌دلیل تفاوت در ساخت URL ترک قابل تعمیم به Media3 نیست. [سورس Media3 1.4.1](https://github.com/androidx/media/blob/1.4.1/libraries/exoplayer_rtsp/src/main/java/androidx/media3/exoplayer/rtsp/RtspMediaTrack.java#L467) · [سورس RTSP سرور go2rtc](https://github.com/AlexxIT/go2rtc/blob/master/pkg/rtsp/server.go) · [راهنمای RTSP در Media3](https://developer.android.com/media/media3/exoplayer/rtsp)

برای HLS نیز `HTTP 200` و حتی `Content-Type: application/vnd.apple.mpegurl` کافی نبودند. پاسخ خالی با خطای `Input does not start with the #EXTM3U header` سازگار بود. در بررسی سرویس، اعتبار playlist، segment یا فریم واقعی را جداگانه بسنجید.

## ۴. پیاده‌سازی نهایی تلویزیون

### انتخاب پروفایل، پلیر و سطح نمایش

- `LiveCamera.resolveUuid` ابتدا Main ثبت‌شده را می‌خواهد. در Solo، انتخاب صریح Main یا نبود Sub، Main برمی‌گردد. در Grid حالت پیش‌فرض Sub است. `mobileStreamId` در مدل وجود دارد و resolver تلویزیون از آن استفاده نمی‌کند.
- `LiveView` کاشی‌های دارای دوربین زنده را به ترتیب چیدمان پیدا می‌کند. در `Build.HARDWARE == "m7332"` یک کاشی برای مسیر سخت‌افزاری انتخاب می‌شود. اولویت با اولین دوربین بدون Sub و سپس اولین دوربین زنده است. بقیهٔ کاشی‌های زنده در Grid مسیر LibVLC می‌گیرند. شروع کاشی‌ها بر اساس ترتیب، گام ۳۰۰ ms و سقف ۱۵۰۰ ms دارد. این تخصیص در تمام Gridهای همین مدل اعمال می‌شود و آزمون فشار اصلی روی ۲×۳ انجام شد.
- ترتیب مسیرها در `LiveTile` برای کاشی زنده `WebRTC آزمایشی → LibVLC در صورت انتخاب → Media3` است. این ترتیب انتخاب پلیر در UI است. سوئیچ WebRTC فقط برای `Dide Negar Main` در ۲×۳ نمایش دارد و پیش‌فرض خاموش است. حالت Solo از Media3 و Main استفاده می‌کند. Grid و Solo در دو شاخهٔ جداگانهٔ Compose ساخته می‌شوند و playerهای شاخهٔ قبلی هنگام خروج آزاد می‌شوند.
- Grid در Media3 و LibVLC از `TextureView` استفاده می‌کند و Solo در Media3 از `SurfaceView`. Media3 برای Grid حالت Zoom و برای Solo گزینهٔ Fit دارد. LibVLC در Grid نسبت تصویر خودش را حفظ می‌کند و ممکن است حاشیهٔ سیاه دیده شود. تناسب تصویر در موبایل نیاز به تصمیم و آزمون UI دارد.

### Media3 سخت‌افزاری و مسیرهای جایگزین

| تنظیم | قبل از اصلاح | نسخهٔ نهایی |
|---|---:|---:|
| حداقل بافر | ۴۰۰ ms | ۱۵۰۰ ms |
| حداکثر بافر | ۱۵۰۰ ms | ۵۰۰۰ ms |
| بافر شروع | ۲۰۰ ms | ۳۵۰ ms |
| بافر بعد از rebuffer | ۴۰۰ ms | ۸۵۰ ms |
| timeout کارخانهٔ RTSP | ۶۰۰۰ ms | ۱۰۰۰۰ ms |
| مهلت اولین فریم | ۶۰۰۰ ms | ۱۴۰۰۰ ms |

- Media3 `1.4.1` با `RtspMediaSource.Factory().setForceUseRtpTcp(true)` و اولویت زمان نسبت به اندازهٔ بافر استفاده شد. `DefaultRenderersFactory.setEnableDecoderFallback(true)` فعال است. اولویت‌دادن آزمایشی به `softwareOnly` از نسخهٔ نهایی حذف شد.
- ترتیب transport در Media3 `RTSP → fMP4 HLS → HTTP fMP4 → آفلاین` است. خطاهای decode در بازهٔ `ERROR_CODE_DECODER_INIT_FAILED..ERROR_CODE_DECODING_FAILED` همان tier را پس از backoff دوباره امتحان می‌کنند. پایان پخش، خطاهای غیرمرتبط با دیکودر و نرسیدن اولین فریم مسیر fallback را جلو می‌برند. پس از شکست مسیرها تلاش معمول از RTSP شروع می‌شود. فاصله‌ها ۵، ۱۵، ۳۰ و حداکثر ۶۰ ثانیه هستند.
- Grid صدا را mute می‌کند و ترک صوتی را غیرفعال می‌گذارد. صدا فقط در Solo برای دوربین دارای `hasAacAudio` و انتخاب کاربر فعال می‌شود. در TV سوییچ صدا می‌تواند session را prepare کند. ماتریس کامل کدک‌های صوتی در همهٔ مسیرها آزمون مستقل نشد.
- وضعیت `LIVE_*` پس از `onRenderedFirstFrame` اعلام می‌شود. `onVideoDecoderInitialized` نام دیکودر، و `onPlayerError` شناسهٔ دوربین، tier و کد خطا را ثبت می‌کند. player در `ON_STOP` متوقف و هنگام dispose آزاد می‌شود. مهلت ۱۴ ثانیه‌ای فقط برای اولین فریم است. مسیر Media3 در این پیاده‌سازی watchdog مستقل برای تصویر یخ‌زده پس از اولین فریم و lifecycle کامل برای کل job retry ندارد. این دو مورد در طراحی موبایل باید پوشش داده شوند.

### LibVLC نرم‌افزاری

`org.videolan.android:libvlc-all:3.7.8` موتور نرم‌افزاری قابل‌حمل را به APK آورد. یک `LibVLC` مشترک به‌صورت reference-counted برای کاشی‌های فعال وجود دارد. هر دوربین session و `MediaPlayer` خودش را دارد. برای هر session، `TextureView` و `IVLCVout` متصل می‌شوند و resize به vout می‌رسد. گزینه‌های دقیق Media به شکل زیر بودند. [مستند VideoLAN Android](https://github.com/videolan/vlc-android/blob/master/README.md)

```text
:codec=avcodec
:avcodec-threads=2
:rtsp-tcp
:network-caching=1000
:no-audio
:no-spu
```

- `:codec=avcodec` مسیر نرم‌افزاری را صریح می‌کند. دو thread و کش ۱۰۰۰ ms برای همین آزمون تنظیم شدند. روی دستگاه دیگر باید CPU، دما، frame drop و تأخیر اندازه‌گیری شوند.
- job فقط در `Lifecycle.State.STARTED` اجرا می‌شود. `displayedPictures` هر ۱ ثانیه خوانده می‌شود. اولین افزایش شمارنده معیار LIVE است. مهلت اولین فریم ۱۴ ثانیه است. ۱۲ ثانیه بدون پیشروی تصویر، پس از اولین فریم، stall محسوب می‌شود. رویداد Error یا End نیز باعث خروج از session می‌شود.
- هر حدود ۳۰ ثانیه پخش دارای پیشروی، شمارنده و زمان ثبت می‌شود و backoff از ابتدا محاسبه خواهد شد. شکست مسیر نرم‌افزاری فقط همان RTSP را با الگوی ۵، ۱۵، ۳۰ و ۶۰ ثانیه تکرار می‌کند. خطای هر دوربین به session خودش محدود می‌شود.
- هنگام پایان یا خروج، listener و resize callback برداشته می‌شوند، `detachViews` روی UI انجام می‌شود و `player.release()` و `media.release()` در cleanup غیرقابل‌لغو روی IO اجرا می‌شوند. موتور مشترک بعد از آزاد شدن آخرین session آزاد می‌شود.
- بارگذاری JNI پیش از ساخت موتور انجام می‌شود تا `LinkageError` در سطح کاشی قابل مدیریت باشد. سازندهٔ LibVLC فهرست mutable می‌گیرد.

### WebRTC آزمایشی و TLS

- وابستگی `io.github.webrtc-sdk:android:144.7559.15` یک `PeerConnectionFactory` و EGL مشترک می‌سازد. هر کاشی `PeerConnection` و `EglRenderer` خودش را دارد. یک transceiver دریافت ویدیو با `RECV_ONLY`، `UNIFIED_PLAN` و `MAXBUNDLE` استفاده می‌شود. فهرست ICE server در این نمونهٔ LAN خالی است.
- signaling متعلق به go2rtc از WebSocket و پیام‌های JSON دارای `type` و `value` استفاده می‌کند. `webrtc/offer` و `webrtc/answer` برای SDP و `webrtc/candidate` برای trickle ICE هستند. candidate محلی تا ارسال offer و candidate دریافتی تا نصب answer نگه‌داری می‌شود. در teardown سوکت، sink، peer و renderer آزاد می‌شوند. بسته‌شدن WebSocket با کد معتبر `1000` پاسخ داده می‌شود. [قرارداد WebSocket در go2rtc](https://github.com/AlexxIT/go2rtc/blob/master/internal/api/ws/README.md)
- اولین به‌روزرسانی قابل‌مشاهدهٔ `TextureView` و RTCStats شامل `framesDecoded` و `decoderImplementation` ثبت می‌شوند. مهلت اولین فریم ۱۲ ثانیه و توقف تصویر ۶ ثانیه است. backoff همان ۵/۱۵/۳۰/۶۰ ثانیه است. این قابلیت در APK برای آزمایش باقی ماند و در آزمون پایداری حالت پیش‌فرض RTSP فعال بود.
- HLS، fMP4، تصویر و WebSocket آزمایشی از `ZagrosHttpClient` موجود استفاده می‌کنند. این client اول trust سیستم، سپس CA اختصاصی اختیاری و در build تلویزیون fallback اثرانگشت leaf تأییدشده را بررسی می‌کند و hostname verification را حفظ می‌کند. برای موبایل CA سازمانی با hostname صحیح، مدیریت چرخش گواهی و مکانیزم اعتماد پلتفرم را مبنا قرار دهید. WebRTC روی شبکهٔ دیگر به بررسی DNS، VPN، ICE و در صورت نیاز TURN سازمانی نیاز دارد. خطای TLS، نبود مسیر شبکه و خطای decoder را جدا ثبت کنید.

### وضعیت UI و تداوم نمایش

`StreamTelemetry` وضعیت اتصال و پروتکل واقعی، ابعاد ویدیو، تخمین bitrate در صورت دسترسی، اولین فریم و پیام خطا را به `LiveTile` می‌دهد. `isLive` وضعیت‌های RTSP، HLS، MP4 و WebRTC را برای sidebar، شمارش و PTZ یکسان تفسیر می‌کند. `GET /api/streams` در ورود و هر ۱۵ ثانیه metadata تولیدکننده را می‌خواند. وجود `medias` در producer وضعیت منبع را نشان می‌دهد و پیشروی فریم روی دستگاه جداگانه بررسی می‌شود. بعضی Mbps/fps در مدل TV از مقادیر اولیه یا پیش‌فرض بازیابی می‌آیند. موبایل باید bitrate/fps اسمی و اندازه‌گیری‌شده را از هم متمایز کند. `LiveView` تا وقتی باز است `LocalView.current.keepScreenOn = true` می‌کند و در dispose مقدار قبلی را می‌گذارد.

## ۵. شواهد پایداری، ساخت و نصب

| اجرا | روش تأیید | نتیجه |
|---|---|---|
| `KEEPON_GRID`، PID `13192` | شمارنده‌ها تا ساعت ۰۹:۴۶:۱۳، بعد از حدود ۴۸۷ ثانیه | `dn-94=12182`، `dn-95=12195`، `dn-98=9777`، `dn-96=12223`، راه‌پله Main با دیکودر سخت‌افزاری. تنها `dn-60` آفلاین گزارش شد |
| `VERIFIED_BUILD_GRID`، PID `13935` | هش فایل نصب‌شده، چند نمونهٔ لاگ و تصویر | اولین فریم‌ها ۰۹:۴۷:۲۷ تا ۰۹:۴۷:۲۹، آخرین نمونهٔ ثبت‌شده ۰۹:۵۲:۳۲ تا ۰۹:۵۲:۳۳. حدود ۳۰۵ ثانیه، صفر خطا برای پنج دوربین سالم |
| شمارندهٔ اجرای نهایی | خروجی `ZagrosSoftwareRTSP` | `dn-94=7630`، `dn-95=7640`، `dn-98=6122`، `dn-96=7659`، تقریباً ۲۵، ۲۵، ۲۰ و ۲۵ fps به‌ترتیب |
| راه‌پله در اجرای نهایی | `first_frame tier=RTSP`، دیکودر فعال در `media.resource_manager` و تغییر تصویر | Media3 با `OMX.MS.AVC.Decoder` و Main. شمارندهٔ LibVLC برای این کاشی وجود ندارد |
| مقایسهٔ دو تصویر ۱۹۲۰×۱۰۸۰ با چند ثانیه فاصله | اختلاف پیکسل از ناحیهٔ ویدیو، آستانهٔ شدت ۵ | درصد تغییر به ترتیب ۶ کاشی `0.4 / 1.3 / 24.6 / 0.7 / 45.4 / 0.0`، حرکت تصویر برای پنج کاشی |
| اجرای تست خودکار نهایی | XML خروجی `testDebugUnitTest` | ۹ تست، صفر failure/error/skip |

در یک نمونهٔ لحظه‌ای از اجرای اولیهٔ ترکیبی، `top` برای فرایند اپ تا `334%` پردازنده از ظرفیت نظری `400%` و حدود `296 MiB` RSS نشان داد. در اجرای با keep-screen-on نمونه‌ای حدود `200%` و حدود `299 MiB` RSS ثبت شد. بار کاری، مرحلهٔ اجرا و نمونه‌گیری کوتاه روی این اعداد اثر دارد. برای موبایل از آن‌ها فقط به‌عنوان دلیل اندازه‌گیری مصرف استفاده کنید. آزمون چنددقیقه‌ای TV به‌اندازهٔ همین بازه شاهد پایداری است. رفتار در کل روز، تعداد بیشتر کاشی، گوشی و بازیابی `dn-60` هنوز باید آزمون شود.

### مسیرهای سورس برای ارجاع

همهٔ مسیرهای زیر نسبت به ریشهٔ checkout هستند. دو فایل موتور WebRTC و LibVLC در checkout آزمون اضافه شدند. در دسترس بودن commit پایه در GitHub فقط سورس قبل از اصلاحات محلی را تضمین می‌کند.

| فایل | مسئولیت |
|---|---|
| `app/src/main/java/com/example/vms/live/LiveData.kt` | چیدمان و ترتیب UUIDهای Main/Sub، دادهٔ دوربین و مشخصات اسمی |
| `app/src/main/java/com/example/vms/live/LiveModels.kt` | `LiveCamera.resolveUuid` و URLهای RTSP، HLS، MP4 و Poster |
| `app/src/main/java/com/example/vms/network/ZagrosStreamPlayerManager.kt` | Media3، factory، track selection، timeout، fallback، retry و telemetry |
| `app/src/main/java/com/example/vms/network/ZagrosSoftwareVideoSurface.kt` | LibVLC نرم‌افزاری، vout، frame count، lifecycle و آزادسازی |
| `app/src/main/java/com/example/vms/network/ZagrosWebRtcVideoSurface.kt` | WebRTC آزمایشی و آمار decoder/render |
| `app/src/main/java/com/example/vms/network/ZagrosHttpClient.kt` | TLS موجود، OkHttp/Coil و وضعیت producer |
| `app/src/main/java/com/example/vms/ui/live/LiveView.kt` | بودجهٔ `m7332`، stagger، حالت Solo و keep-screen-on |
| `app/src/main/java/com/example/vms/ui/live/LiveTile.kt` | مسیر نمایش، poster، badge و telemetry کاشی |
| `app/src/main/java/com/example/vms/ui/live/LiveActionPanel.kt` و `VmsViewModel.kt` | وضعیت Sidebar، PTZ و انتشار state |
| `app/build.gradle.kts` و `gradle/libs.versions.toml` | نسخهٔ کتابخانه‌ها و dependencyهای native |

### بازتولید یک build قابل‌نصب

محیط آزمون از JDK Temurin 21، Gradle `9.3.1`، AGP `9.1.1`، SDK Platform `36.1` و Build Tools `36.0.0` استفاده کرد. در این محیط `package.xml` سازگار برای SDK minor لازم شد. برای دریافت `androidx.collection:collection:1.4.0` از میزبان جایگزین رسمی Google Maven در init script محلی استفاده شد. `--no-configuration-cache` مسیر خطای config-cache/KSP همان build را حذف کرد. `--offline` در فرمان‌های پایانی از cache آماده استفاده می‌کند. buildهای تازه ابتدا باید وابستگی‌ها را دریافت کنند.

کلید امضای APK اولیه در checkout موجود نبود. برای حفظ نصب اصلی، Gradle init script به build آزمایشی `applicationIdSuffix = '.webrtctest'` و نام لانچر جدا داد. `-PstandardVmsBuild` در همان init script این دو override را خاموش می‌کند و با تست نام عادی برنامه سازگار است. `adb install -r` روی شناسهٔ آزمایشی، آزمایش قبلی را به‌روز کرد. برای build موبایل از scheme امضا و flavorهای پروژهٔ موبایل استفاده کنید. APK سراسری TV هر چهار ABI را در خود دارد و بزرگ است. App Bundle یا APK split با ABI دستگاه، اندازهٔ انتقال را کاهش می‌دهد.

| نسخهٔ بررسی‌شده | SHA-256 | نقش در دیباگ |
|---|---|---|
| `VMS-TV-1.3.apk` | `cbb009e70d10caeb70a26a0a33c79c037fdffc196ab40452748c2175770c7fcc` | بازتولید روی نسخهٔ کاربر و بررسی DEX و Manifest پیش از دسترسی به پروژهٔ Gradle |
| `VMS-TV-WebRTC-Test.apk` | `83ed806639c3db43f37bede1a77fa2b4f60c2bff46bd4ac38d54a3e6f7da9ba2` | نسخهٔ آزمایشی دارای WebRTC و اصلاح URL RTSP، تأییدشده با هش نصب در مرحلهٔ میانی |
| `VMS-TV-Live-Stability-Test.apk` | `15b76dc55f33f442924f5872c2722cab9cef00902d5727dd0cadcbf245ebd38a` | نسخهٔ نهایی با مسیر نرم‌افزاری، تخصیص دیکودر و روشن‌ماندن نمایشگر |

در پروژهٔ مبنا `compileSdk` برابر ۳۶ با minor API ۱ است. سند M-DIS برای شناسهٔ بسته و سطح SDK مقادیر هدف دیگری داشت. برای مقایسهٔ APKها، Manifest واقعی و هش باینری ملاک قرار گرفتند. هنگام capture، خروجی `adb exec-out screencap -p` در این firmware گاهی پیش از امضای PNG متن دستگاه داشت. برای بررسی تصویر، بایت‌ها از ابتدای امضای PNG خوانده شدند. این مورد به شبکه یا player مربوط نبود.

نمونهٔ فرمان‌ها با ابزارهای روی `PATH` و init script آزمایشی در checkout محلی:

```bash
gradle -I /path/to/webrtc-test.init.gradle -PstandardVmsBuild \
  --no-configuration-cache --offline :app:testDebugUnitTest
gradle -I /path/to/webrtc-test.init.gradle \
  --no-configuration-cache --offline :app:assembleDebug

adb connect 192.168.2.77:5555
adb -s 192.168.2.77:5555 install -r VMS-TV-Live-Stability-Test.apk
adb -s 192.168.2.77:5555 shell am start \
  -n com.aistudio.vmstv.qkxmpz.webrtctest/com.example.MainActivity
sha256sum VMS-TV-Live-Stability-Test.apk
adb -s 192.168.2.77:5555 shell \
  'pm path com.aistudio.vmstv.qkxmpz.webrtctest | sed "s/^package://" | xargs sha256sum'
```

بدنهٔ لاگ و عکس‌های دوربین برای بازتولید لازم نیستند. نام فایل‌های شواهد محلی `vms-grid.log`، `vms-grid-return2.log`، `vms-grid-codecs.txt`، `rtsp-compare.log`، `rtsp-grid-fixed.log`، `live-stability-final-device.log` و XMLهای نهایی `app/build/test-results/testDebugUnitTest/TEST-*.xml` است. فایل `live-stability-tests.log` اجرای ناموفق قبلی را نشان می‌دهد. نام stage در `logcat` برای جداسازی اجراها `MIXED_ENTER`، `VLC_GRID`، `FINAL_GRID`، `KEEPON_GRID` و `VERIFIED_BUILD_GRID` بود.

## ۶. طراحی انتقال به اندروید موبایل

### ترتیب اجرا

1. در پروژهٔ موبایل، Live View، کاشی‌ها، مدل دوربین، ساخت URL، انتخاب player، trust config و lifecycle فعلی را پیدا کنید. هر ID و endpoint را از registry واقعی همان محیط بخوانید و جدول بالا را به‌عنوان دادهٔ مرجع برای آزمون محیط Dide Negar استفاده کنید. `cameraId`، `streamUuid`، پروفایل انتخابی و `sessionId` را به‌صورت مستقل نگه دارید.
2. Grid از پروفایل موجود و سبک‌تر استفاده کند. برای گوشی `Mobile` فقط در صورت ثبت و تأیید عملی، سپس `Sub` و در نبودشان `Main` یک ترتیب پیشنهادی است. کیفیت Main را برای Solo حفظ کنید. خروج از Grid یا off-screen شدن هر کاشی، slot دیکودر آن را آزاد کند. هنگام بازگشت، playerهای visible دوباره وارد بودجه شوند. تغییر layout، scroll، چرخش صفحه و navigation باعث ساخت هم‌زمان session قدیمی و جدید نشوند.
3. با Media3 و URL سادهٔ RTSP/TCP شروع کنید. از انتخاب ترک صدا داخل player استفاده کنید. قابلیت دیکودر را از دستگاه بخوانید، سقف پایدار را با اجرا بسنجید و بودجهٔ هم‌زمان را در یک scheduler مدیریت کنید. ظرفیت مدل `m7332` دادهٔ TV است. برای پروفایل‌های کاری موبایل، دیکودر سخت‌افزاری را به استریم پرهزینه یا Solo بدهید و ظرفیت LibVLC را با یک یا چند Sub سبک، روی دستگاه هدف اندازه بگیرید. نمایش تعداد زیاد Main باید در بودجهٔ واقعی دستگاه قرار بگیرد.
4. خطای codec و reclaim را داخل مسیر decoder حل کنید. پس از آزاد شدن slot، retry همان transport یا مهاجرت کنترل‌شده به نرم‌افزاری را بررسی کنید. خطای session شبکه یا منبعِ دارای پاسخ نامعتبر را به سیاست transport و retry بسپارید. اگر شرایط کافی نیست، حالت محدودیت دستگاه یا offline را در خود کاشی نمایش دهید. برای کاهش بار، مسیر downgrade می‌تواند profile سبک‌تر، کاهش تعداد ویدیوهای هم‌زمان یا mosaic موجود روی سرور باشد. در موجودی آزموده‌شده mosaic ثبت نشده بود و راه‌اندازی آن وظیفهٔ مستقل سرور است.
5. برای هر session اولین فریم و پیشروی بعدی را اندازه بگیرید. `STATE_READY`، پاسخ `200` و دریافت SDP نشانه‌های مرحلهٔ اتصال‌اند. UI را با فریم واقعی LIVE کنید. watchdog جدا برای startup و stall بگذارید. پس از پخش سالمِ قابل‌اندازه‌گیری، شمارندهٔ retry را reset کنید. برای موبایل `5s/15s/30s/60s` نقطهٔ شروع است و jitter محدود مانع شروع هم‌زمان چند retry می‌شود. قطع یک منبع باید فقط همان کاشی را تحت تأثیر قرار دهد.
6. تمام کار اتصال، retry، listenerها و resourceهای native را به lifecycle صفحه یا visibility مناسب گره بزنید. background، lock، تغییر شبکه، چرخش و بازگشت به اپ را پوشش دهید. callback از session قدیمی فقط در صورت تطبیق `sessionId` اجازهٔ تغییر UI داشته باشد. LibVLC برای اجرای UI test در JVM پشت abstraction قابل تزریق یا fake قرار بگیرد. اجرای native و توان decoder را روی گوشی واقعی بسنجید.
7. روشن‌ماندن نمایشگر را به Live View و سیاست محصول محدود کنید. در دستگاه موبایل اثر باتری، دما و رفتار پس از خروج از صفحه را بسنجید. شراکت Factory یا موتور در حالت چندکاشی را حفظ کنید و برای هر کاشی تنها session ضروری و Surface فعال نگه دارید. هر مسیر JNI باید ABI مربوط را در artifact داشته باشد.

### نمونهٔ ارجاع Kotlin

کد زیر بخش مشترک Media3 را نشان می‌دهد. تعامل با UI، TLS، cleanup و policy انتخاب پروفایل در کلاس‌های واقعی پروژه پیاده می‌شود. اعداد از آزمون TV آمده‌اند و نقطهٔ شروع تنظیم موبایل‌اند.

```kotlin
val media = MediaItem.fromUri("rtsp://zagros.prod.didenegar.local:8554/$streamUuid")
val rtsp = RtspMediaSource.Factory()
    .setForceUseRtpTcp(true)
    .setTimeoutMs(10_000L)
    .createMediaSource(media)

val rendererFactory = DefaultRenderersFactory(context)
    .setEnableDecoderFallback(true)
val loadControl = DefaultLoadControl.Builder()
    .setBufferDurationsMs(1_500, 5_000, 350, 850)
    .setPrioritizeTimeOverSizeThresholds(true)
    .build()

val player = ExoPlayer.Builder(context, rendererFactory)
    .setLoadControl(loadControl)
    .build()
player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !allowSoloAudio)
    .build()
player.setMediaSource(rtsp)
player.prepare()
player.play()
```

### ثبت رویداد و معیار پذیرش پیشنهادی

| سناریو | اندازه‌گیری و معیار |
|---|---|
| تک‌دوربین در LAN | اولین فریم Main، نام decoder، زمان اولین فریم و پیشروی؛ صدا فقط برای دوربین و حالت دارای پشتیبانی |
| چهار Sub به‌همراه Main راه‌پله | شمار فریم هر پنج کاشی حداقل ۵ دقیقه پیوسته جلو برود. شمار تغییر transport، stall و reconnect هر کاشی ثبت شود. در این شبکهٔ سالم معیار اولیه صفر reconnect است |
| پخش طولانی روی گوشی واقعی | اجرای ۳۰ تا ۶۰ دقیقه‌ای روی حداقل یک گوشی ضعیف‌تر و یک گوشی معمول، ثبت CPU، RSS، thermal، افت فریم، تأخیر و باتری با تنظیم روشنایی معین |
| دوربین بیرونی یا منبع قطع | خطای منبع همان کاشی، backoff صعودی و مستقل، پنج کاشی دیگر در حال پیشروی؛ پس از بازگشت منبع فقط همان کاشی ریکاور شود |
| ورود/خروج Solo و تغییر چیدمان | شروع Main در Solo، slotهای قبلی آزاد، برگشت به پروفایل Grid، چرخه‌های تکراری بدون افزایش player/thread/surface باقی‌مانده |
| background، lock، rotate و network switch | توقف job و decoder در خروج، یک بار setup معتبر بعد از بازگشت، callback قدیمی کنار گذاشته شود، حالت live فقط بعد از فریم |
| خطای TLS یا نبود مسیر | log ساختارمند و وضعیت قابل تشخیص برای DNS، TLS، session یا رسانه؛ اعتبارسنجی CA و hostname روشن بماند |
| لاگ پرفورمنس | `cameraId`, `sessionId`, `profile`, `protocol`, `decoder`, `resolution`, `firstFrameMs`, `renderedFrames`, `droppedFrames`, `elapsedMs`, `failureClass`, `retryDelayMs`؛ گزارش دوره‌ای کافی است |

فرمان‌های زیر برای دیدن تنظیمات دستگاه، رخداد دیکودر و آزمون خط زمانی مفیدند. یک desktop متصل به همان LAN، نمونهٔ مناسبی برای کنترل سلامت منبع است.

```bash
adb -s "$SERIAL" shell getprop ro.build.version.sdk
adb -s "$SERIAL" shell getprop ro.hardware
adb -s "$SERIAL" shell getprop ro.product.cpu.abilist
adb -s "$SERIAL" shell dumpsys media.resource_manager
adb -s "$SERIAL" shell dumpsys window windows
adb -s "$SERIAL" logcat -d -v threadtime \
  ZagrosLive:V ZagrosSoftwareRTSP:V ZagrosWebRTC:V AndroidRuntime:E '*:S'
ffprobe -v error -rtsp_transport tcp -show_entries stream=codec_name,width,height \
  "rtsp://zagros.prod.didenegar.local:8554/$STREAM_UUID"
```

## ۷. برداشت فنی از باگ‌ها برای گوشی‌های اندرویدی

### اگر همان علامت روی گوشی دیده شد

| علامت در گوشی | برداشت از دیباگ TV | آزمایش تفکیک‌کننده و اقدام |
|---|---|---|
| یک دوربین در Solo تصویر دارد و با اضافه شدن چند کاشی قطع می‌شود | احتمال رقابت دیکودر، حتی برای Sub. در تلویزیون چند کاشی هنگام اضافه شدن player دیگر منابعشان را از دست می‌دادند | همان stream و همان profile را یک بار تنها و بعد در تعداد ۲، ۳ و ۵ کاشی اجرا کنید. نام decoder، `ERROR_INSUFFICIENT_RESOURCE` و `ERROR_RECLAIMED` و ترتیب آزادسازی را ثبت کنید. پس از reclaim نمونهٔ دیکودر را آزاد کنید و بازسازی را به گرفتن slot جدید وابسته کنید. [Android CodecException](https://developer.android.com/reference/android/media/MediaCodec.CodecException) |
| HLS یا VLC تصویر دارد و Media3 RTSP با `SETUP 400` متوقف می‌شود | مورد بازتولیدشدهٔ حمل query به URL ترک در Media3 و parser سمت Zagros | URL سادهٔ UUID را با RTSP/TCP آزمون کنید. ترتیب `DESCRIBE → SETUP → PLAY → RTP → اولین فریم` را ثبت کنید و نسخهٔ Media3 را در گزارش بنویسید. |
| تنها یک کاشی در اپ و مرورگر غیرفعال است | احتمال قطع منبع، مثل Exterior و دو پروفایل ثبت‌شدهٔ آن | دقیقاً UUID و profile همان کاشی را مقایسه کنید. `HTTP 200` با playlist خالی و RTSP `404` شواهد جداگانه‌اند. اگر قطع منبع تأیید شد، retry فقط برای همان دوربین ادامه پیدا کند. |
| همهٔ تصاویر بعد از تغییر شبکه با هم قطع می‌شوند | احتمال از دست رفتن مسیر مشترک به Zagros، DNS داخلی، تغییر VPN یا مجوز LAN | نتیجهٔ DNS و اتصال به gateway را برای شبکهٔ فعلی ثبت کنید. با `ConnectivityManager.NetworkCallback` تغییر شبکه را دنبال کنید. پس از برگشت مسیر هر کاشی را یک بار و به‌صورت مرحله‌ای وصل کنید. Wi-Fi بدون اینترنت عمومی هم ممکن است به Zagros دسترسی داشته باشد. [Android Connectivity](https://developer.android.com/develop/connectivity/network-ops/reading-network-state) |
| با چرخاندن گوشی، اسکرول یا باز کردن پنجرهٔ دوم تصویر سیاه می‌شود | روی TV دیده شد که وضعیت Surface و پیش‌زمینه می‌تواند مستقل از رسیدن داده تغییر کند. در گوشی، race بین UI و player یک فرضیهٔ آزمون‌پذیر است | زمان `surface attach/detach`، lifecycle و نسل session را ثبت کنید. بعد از تغییر UI تنها Surface متعلق به session فعلی وصل باشد. در render جدید فریم را دوباره تأیید کنید. [Media3 Surface types](https://developer.android.com/media/media3/ui/surface) |
| بعد از ۱۰ تا ۳۰ دقیقه نرم‌افزار کند می‌شود و فریم افت می‌کند | چهار decoder نرم‌افزاری روی TV فریم دادند و CPU قابل‌توجهی مصرف کردند. روی گوشی دفع گرما و باتری رفتار طولانی را تغییر می‌دهند | delta فریم، dropped frames، CPU و وضعیت حرارتی را در طول زمان ثبت کنید. هنگام افت پایدار، پروفایل یا تعداد پخش هم‌زمان را یک پله کاهش دهید. [Android Thermal API](https://developer.android.com/games/optimize/adpf/thermal) |
| اپ قبل از اولین فریم بسته می‌شود یا فقط روی بعضی گوشی‌ها LibVLC/WebRTC بالا نمی‌آید | نسخهٔ TV دو نمونهٔ مشخص داشت. سازندهٔ LibVLC فهرست mutable می‌خواست و شکست JNI می‌توانست فرایند JVM را خاتمه دهد | لاگ loader، ABI، نسخهٔ native SDK و اندازهٔ page را بررسی کنید. مسیر JNI را روی APK یا split نصب‌شده تست کنید و خرابی موتور را به خطای یک کاشی یا انتخاب پلیر دیگر تبدیل کنید. [راه‌نمای Android برای صفحات ۱۶ KiB](https://developer.android.com/guide/practices/page-sizes) |

### سیاست پیشنهادی برای کیفیت و ظرفیت پخش

برداشت من از آزمون‌ها این است که سه تصمیم باید در کد از هم مستقل باشند. پروفایل تعیین می‌کند هر کاشی چقدر داده و کار دیکود دارد. transport تعیین می‌کند داده چطور به دستگاه می‌رسد. scheduler تعیین می‌کند کدام کاشی و کدام decoder اجازهٔ شروع دارد. در TV، تغییر transport به‌تنهایی فشار دیکودر را کم نکرد. ساختن چهار decoder نرم‌افزاری هم هزینهٔ پردازنده داشت. بنابراین در موبایل، برای پنج کاشی به‌صورت هم‌زمان تلاش کنید و عملکرد واقعی دستگاه را در تصمیم دخیل کنید.

- از کاشی‌های visible و پروفایل سبک شروع کنید. ترتیب پیشنهادی اولویت `Solo → کاشی انتخاب‌شده → بقیهٔ کاشی‌های visible` است. برای تصمیم، وضوح، fps، profile/level و نوع decoder را به همراه تعداد session در نظر بگیرید. کاهش مؤثر هزینه با گرفتن استریم سبک‌تر از سرور یا محدود کردن session فعال حاصل می‌شود. کوچک کردن ابعاد View به‌تنهایی بار دیکود همان ورودی ۱۰۸۰p را پایین نمی‌آورد.
- Media3 سخت‌افزاری انتخاب اولیهٔ قابل‌آزمون است. پس از شواهد خطای decoder، slot آزاد کنید و حداکثر به‌اندازهٔ بودجهٔ آزموده‌شده به نرم‌افزار تکیه کنید. در دستگاهی که بودجه کمتر از تعداد کاشی‌های visible است، کاشی منتخب را زنده نگه دارید و در بقیه وضعیت محدودیت و آخرین فریم یا snapshot دارای برچسب زمان نشان دهید. این حالت را در گزارش test به‌عنوان پخش همهٔ کاشی‌ها ثبت نکنید. اگر نمایش هم‌زمان همهٔ تصاویر روی ضعیف‌ترین گوشی شرط قطعی محصول است، پروفایل‌های سبک‌تر یا استریم ترکیبی سمت سرور را هم ارزیابی کنید.
- خروج از Solo، اسکرول سریع و تغییر layout را با `sessionId` و آزادسازی واقعی slot هماهنگ کنید. callback دیررس از player قبلی حق ندارد وضعیت کاشی جدید را تغییر دهد. برای battery و thermal از کاهش مرحله‌ای و بازگشت با فاصله پس از چند نمونهٔ پایدار استفاده کنید. آستانه‌ها، تعداد thread و backoff را قابل تنظیم نگه دارید و در گزارش دستگاه مشخص کنید چه قاعده‌ای فعال شد.
- در Solo و Grid ساده `SurfaceView` را با `TextureView` روی همان گوشی مقایسه کنید. `SurfaceView` معمولاً مصرف کمتری دارد. `TextureView` برای تعامل‌هایی مانند crop، transform یا animation ممکن است مناسب‌تر باشد. اگر مشکل هنگام scroll یا transition ظاهر می‌شود، lifecycle سطح، dropped frames و CPU را برای هر دو نوع با یک profile ثابت مقایسه کنید. [Media3 Battery consumption](https://developer.android.com/media/media3/exoplayer/battery-consumption) · [Media3 Surface types](https://developer.android.com/media/media3/ui/surface)

### ماتریس دستگاه واقعی، با پوشش سامسونگ

نام «Samsung» را به سیاست انتخاب decoder تبدیل نکنید. ویژگی قابل ثبت برای هر ردیف، شمارهٔ مدل دقیق `SM-…`، چیپ/سخت‌افزار، Android SDK، نسخهٔ One UI، build سیستم، ABI فرایند، اندازهٔ page، نام decoder واقعی و نسخهٔ APK است. از دستگاه‌های موجود سازمان انتخاب کنید و برای SKU یا firmware متفاوت، نتیجهٔ جدا ثبت کنید.

| ردیف اولویت‌دار | نمونهٔ رده | پوشش مورد انتظار |
|---|---|---|
| سامسونگ اقتصادی یا قدیمی‌تر | Galaxy A یا M نزدیک به پایین‌ترین ردهٔ مورد پشتیبانی محصول | آزمون سقف از ۱ تا ۵، فشار LibVLC، حافظهٔ آزاد پایین، Battery Saver، قفل و بازگشت |
| سامسونگ میان‌رده | Galaxy A رایج میان کاربران، با مدل دقیق | پنج منبع سالم، ۳۰ دقیقه پخش، Wi-Fi داخلی و تعویض Wi-Fi/VPN، اسکرول Grid و ورود/خروج Solo |
| سامسونگ پرچم‌دار | Galaxy S، پوشش انواع Exynos و Snapdragon در صورت وجود هر دو در بازار هدف | کنترل نام decoder و سقف روی هر SKU، fullscreen ۱۰۸۰p، شتاب سخت‌افزاری، split APK و firmware به‌روز |
| مرجع خارج از سامسونگ | یک گوشی نزدیک به Android پایه و یک مدل با چیپ یا سازندهٔ متفاوت | آزمون A/B با همان APK، جریان و شبکه برای تشخیص اختلاف OS و chipset |
| Fold یا تبلت در صورت پشتیبانی محصول | Galaxy Z یا Tab | تغییر اندازهٔ پنجره، fold/unfold یا split-screen بدون player دوتایی، حرکت از Grid به Solo و برگشت |

در هر رده یک بار آزمایش را روی Wi-Fi سازمانی و با artifact واقعی Release یا build معادل آن انجام دهید. در گوشی‌های Galaxy، حالت‌های معمول و Power Saving، قفل/باز شدن، خانه/بازگشت، دیدن دوربین با چرخش و در صورت پشتیبانی split-screen را ثبت کنید. Samsung Remote Test Lab برای نصب، UI و اجرای نمونهٔ مجاز روی دستگاه Galaxy کاربرد دارد. برای منابع `.local`، تأیید نهایی روی دستگاهی انجام شود که مسیر مجاز به LAN سازمان و TLS معتبر دارد. [Samsung Remote Test Lab](https://developer.samsung.com/remote-test-lab) · [تست Foldable سامسونگ](https://developer.samsung.com/galaxy-z/testing.html)

### جزئیات انتشار و شبکه در موبایل

- با LibVLC یا WebRTC، تمام کتابخانه‌های native موجود در APK نهایی یا split را برای ABI دستگاه و سازگاری ۱۶ KiB بررسی کنید. از `adb shell getconf PAGE_SIZE` برای ثبت اندازهٔ page و از `zipalign -c -P 16 -v 4 app.apk` برای بررسی alignment بسته استفاده کنید. alignment ورودی APK و ELF هر `.so` دو بررسی جدا هستند. نصب و باز کردن مسیر واقعی LibVLC و WebRTC روی دستگاه یا محیط ۱۶ KiB بخشی از آزمون است. [Android 16 KB page-size support](https://developer.android.com/guide/practices/page-sizes)
- دسترسی داخلی را با DNS واقعی و نام TLS سرور بررسی کنید. در گوشی روی دیتای همراه یا شبکهٔ مهمان، امکان باز شدن بخش‌های دیگر اپ نشانهٔ دسترسی به `zagros.prod.didenegar.local` نیست. برای Android 17 و `targetSdk ≥ 37`، در صورت کاربرد اتصال مستقیم به LAN، flow اعلام و دریافت `ACCESS_LOCAL_NETWORK` و حالت رد یا پس‌گرفتن مجوز را در تست اضافه کنید. طبق مستند فعلی Android، برای `targetSdk ≤ 36` دسترسی ضمنی با `INTERNET` اعمال می‌شود. [Android Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- status زنده را از پیشروی فریم روی همان Surface بگیرید و بازیابی را از یک timer مشترک ساده برای همهٔ دوربین‌ها جدا نگه دارید. اندازه‌گیری زمان آماده‌شدن را از درخواست session تا اولین فریم بگیرید. تعداد sessionهای decoder پس از خروج از Live، تغییر اپ و بازگشت را ثبت کنید تا نشت در اجرای چنددقیقه‌ای آشکار شود.

### نتیجه‌ای که برای هر گوشی باید گزارش شود

هدف پذیرش اولیه برای هر دستگاه در دامنهٔ پشتیبانی، پخش هم‌زمان همان پنج ورودی سالم برای حداقل پنج دقیقه با پیشروی فریم در همهٔ آن‌ها و صفر توقف یا اتصال مجدد ثبت‌شده روی شبکهٔ سالم است. پخش ۳۰ تا ۶۰ دقیقه‌ای، حداقل یک سناریوی بازیابی شبکه و چند چرخهٔ ورود و خروج نیز نتیجهٔ مستقل داشته باشند. برای آزمون قطع عمدی، زمان بازیابی را از لحظهٔ برگشت دسترسی اندازه بگیرید. نقطهٔ شروع پیشنهادی برای هدف بازیابی، اولین فریم حداکثر ۱۵ ثانیه پس از تأیید دسترسی مجدد است و باید با آمار گوشی و شبکهٔ هدف اعتبارسنجی شود.

| مدل و نرم‌افزار | آزمون و محیط | کاشی‌های زنده و decoder هرکدام | زمان اولین فریم و طول پخش | stall / reconnect / drop | CPU، دما و نتیجه |
|---|---|---|---|---|---|
| `SM-… / Android … / One UI …` | Grid ۵ کاشی، LAN، Release، ۳۰ دقیقه | گزارش `cameraId + profile + decoder` | میانه و بیشینهٔ زمان شروع، مدت پیوسته | شمار هر رخداد به تفکیک کاشی | نمونهٔ شروع و پایان، `Pass` / `Degraded` / `Fail` |

داده‌های این بخش طرح تست و برداشت از دیباگ تلویزیون‌اند. برای هیچ گوشی سامسونگ هنوز نتیجهٔ اجرای این نسخهٔ موبایل ثبت نشده است.

## ۸. پرامپت آمادهٔ Google AI Studio

متن زیر را همراه همین سند و سورس پروژهٔ موبایل به AI Studio بدهید. بخش‌های قبلی شواهد دیباگ و مرجع مهندسی‌اند. اجرای آزمون‌های پخش در وظیفهٔ محلی Antigravity و روی شبکهٔ سازمان انجام می‌شود. محیط ابری AI Studio به سرویس‌ها و دوربین‌های `.local` دسترسی ندارد.

> مسیر پخش Live پروژهٔ اندروید موبایل VMS را پیاده‌سازی کن. ماژول پخش، registry دوربین‌ها، UI کاشی، لایهٔ شبکه و lifecycle موجود را مبنا قرار بده. جدول UUID و قراردادهای Zagros در این سند مرجع نگاشت و ساخت URL هستند. رفتار ورود، چیدمان و احراز هویت موجود را در مسیر جدید لحاظ کن.
>
> در Media3 از RTSP/TCP با آدرس `rtsp://<gateway>:8554/<uuid>` استفاده کن. دلیل حذف query در این سند آمده است. ترک صوتی Grid را با track selection غیرفعال کن و صدای Solo را تنها در دوربین واجد شرایط و به انتخاب کاربر فعال کن. Grid پروفایل ثبت‌شدهٔ `Mobile → Sub → Main` و Solo پروفایل Main را انتخاب کند. برای خطاهای شبکه و transport از HLS fMP4 و HTTP fMP4 طبق قرارداد استفاده کن. خطای decoder را با آزادسازی slot و تصمیم مستقل دربارهٔ دیکودر مدیریت کن.
>
> scheduler قابل تنظیم برای تعداد session و بودجهٔ دیکودر بساز. `getMaxSupportedInstances()` را به‌عنوان سقف تخمینی بخوان و خطاهای runtime را به سیاست کاهش فشار وصل کن. اولویت را به Solo و کاشی‌های انتخاب‌شده و قابل مشاهده بده. LibVLC نرم‌افزاری را با `avcodec` فقط به‌عنوان مسیر محدود و قابل‌تنظیم برای استریم سبک در نظر بگیر. مقدار `m7332` و بودجهٔ یک دیکودر سخت‌افزاری متعلق به تلویزیون مرجع‌اند. روی Samsung و سایر گوشی‌ها از قابلیت دستگاه و بازخورد runtime استفاده کن. برای firmware، ABI، صفحات ۱۶ KiB و هر مسیر JNI بسته‌بندی سازگار فراهم کن. WebRTC در صورت وجود، گزینه‌ای مستقل و آزمایشی باشد.
>
> برای هر دوربین `sessionId`، اولین فریم، watchdog پیشروی تصویر، retry مستقل با backoff و jitter، و وضعیت Live/Connecting/Offline با دلیل مناسب پیاده کن. LIVE را به فریم واقعی وابسته کن. هنگام تغییر چیدمان یا lifecycle، Surface، slot و jobهای session قبلی را آزاد کن و callback قدیمی را کنار بگذار. تغییر شبکه را به بازیابی مرحله‌ای وصل کن. TLS و hostname verification سازمانی را حفظ کن. خراب بودن یک منبع، از جمله `Exterior · Camera 01`، به وضعیت همان کاشی محدود شود. نام دیکودر، زمان اولین فریم، شمار فریم، علت خطا و زمان retry را در telemetry قابل‌جمع‌آوری قرار بده.
>
> تحویل این مرحله شامل کد پیاده‌سازی‌شده در پروژهٔ موبایل، فهرست فایل‌های تغییرکرده، تنظیمات قابل تغییر، دستور ساخت APK و محل خروجی APK باشد. دستورهای بخش ۹ برای اجرای محلی در Antigravity هستند.

## ۹. وظیفهٔ جداگانهٔ Antigravity در شبکهٔ محلی

این بخش برای اجرای محلی پس از دریافت APK موبایل است. فایل ورودی باید از پروژهٔ موبایل ساخته شده باشد. بستهٔ TV و APKهای نمونهٔ ابزار ساخت برای تأیید Live موبایل کاربرد ندارند. شبیه‌ساز x86_64 یک دستگاه مرجع برای نصب، شبکه، UI و رفتار پلیر است. ظرفیت دیکودر، دما، باتری و رفتار One UI در ماتریس گوشی‌های فیزیکی جدا ثبت می‌شوند.

1. AVD گوشی را بوت کنید و `sys.boot_completed=1`، شناسهٔ ADB و ABIها را بخوانید. اگر APK کتابخانهٔ native دارد، ABI بسته و ABIهای مهمان باید مشترک باشند. APKهای split را با مجموعهٔ مناسب نصب کنید. [Android Emulator](https://developer.android.com/studio/run/emulator)
2. از داخل مهمان، DNS نام `zagros.prod.didenegar.local` و دسترسی RTSP روی `8554` و HTTPS روی `443` را بررسی کنید. IP مستقیم برای تفکیک مشکل DNS از مسیر مفید است. برای HTTPS و WSS نام اصلی و CA مورداعتماد را حفظ کنید. `10.0.2.2` alias رابط loopback میزبان است. [شبکهٔ Android Emulator](https://developer.android.com/studio/run/emulator-networking-address)
3. APK موبایل را با `adb -s <emulator-serial> install -r <mobile.apk>` نصب کنید، بسته و ورودی آن را از Manifest یا ADB پیدا کنید و Live View را با نشست مجاز باز کنید. پیش از گزارش پخش، بستهٔ نصب‌شده و نسخه را ثبت کنید.
4. ابتدا Solo روی یکی از ورودی‌های سالم، سپس Grid با پنج ورودی در دسترس را اجرا کنید. اولین فریم، پیشروی واقعی هر کاشی، افت فریم، انتخاب decoder و تعداد retry را ثبت کنید. Grid را دست‌کم پنج دقیقه باز بگذارید. `dn-60` در زمان گزارش TV خطای منبع داشت و وضعیت روز آزمون جدا خوانده شود.
5. آزمون اسکرول، rotate، رفتن به Home و برگشت، ورود/خروج Solo و بازیابی شبکه را اجرا کنید. نتیجهٔ هر سناریو را با شناسهٔ APK، API مهمان، نام decoder و زمان ثبت کنید. اگر شبکه، APK یا ثبت فریم مانع است، همان مرحله را جداگانه گزارش کنید.

### وضعیت آماده‌سازی روی سیستم محلی

آزمون ۷ دسامبر ۲۰۲۶ روی `VMS_Mobile_API34` با پروفایل Pixel 5، Android 14 / API 34 و شتاب KVM اجرا شد. بوت کامل شد و `adb` شناسهٔ `emulator-5554` و ABIهای `x86_64,arm64-v8a` را گزارش کرد. سازگاری کتابخانه‌های native با ABI باید روی APK تحویلی بررسی شود. فایل‌های دادهٔ AVD به‌دلیل فضای آزاد دیسک خانگی در `/tmp/vms-mobile-avd.hi6jHB` قرار دارند. اگر سیستم این مسیر موقت را پاک کرد، AVD را با همان نام و تصویر نصب‌شده در یک مسیر دارای فضای کافی بسازید.

```bash
source /home/parham7/Documents/Codex/android-toolchain/env.sh
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
"$ANDROID_HOME/emulator/emulator" -avd VMS_Mobile_API34 \
  -port 5554 -dns-server 192.168.2.2 -no-snapshot -gpu auto
```

| بررسی از داخل شبیه‌ساز | نتیجه |
|---|---|
| DNS و TCP/443 | هر دو نام `zagros.prod.didenegar.local` و `vms.prod.didenegar.local` به `192.168.2.85` رسیدند و اتصال TCP/443 برقرار شد. DNS شبکه با `-dns-server 192.168.2.2` به مهمان داده شد. |
| HTTPS با مخزن اعتماد پیش‌فرض Android | هر دو میزبان خطای `Trust anchor for certification path not found` دادند. برای ورود یا fallback روی HTTPS، زنجیرهٔ گواهی سرور و CA تأییدشدهٔ سازمان را مطابق تنظیمات اعتماد اپ بررسی کنید. |
| RTSP/TCP یکی‌یکی | `dn-94`، `dn-95`، `dn-98`، `dn-96` و `dn-88` در `DESCRIBE`، `SETUP` و `PLAY` پاسخ `200` دادند و هدر بستهٔ RTP ویدیو دریافت شد. `dn-60` در `DESCRIBE` پاسخ `404` داد. |
| RTSP/TCP هم‌پوشان | در شروع یک‌جای پروب با نام میزبان پنج نشست timeout شدند. در تکرار با اتصال TCP به IP داخلی Zagros، حفظ نام میزبان در URI و فاصلهٔ شروع ۳۰۰ میلی‌ثانیه، هر پنج ورودی بالا RTP دادند. چون دو متغیر تغییر کرد، علت timeout اول مشخص نیست. |
| تست اپ موبایل | APK موبایل در دسترس نبود. نصب، رندر فریم، پایداری پنج‌دقیقه‌ای و بازیابی اتصال پس از دریافت APK بررسی می‌شوند. تأیید سازگاری سامسونگ به آزمون روی گوشی واقعی هم نیاز دارد. نتیجهٔ RTSP بالا دریافت داده در سطح شبکه را ثبت می‌کند. |
