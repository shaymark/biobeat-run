# Biobeat Run

גרסה **1.5.0** (`versionCode 6`).

אפליקציית ריצה ממותגת לביוביט — **Walk the Talk** לקראת מקצה 5 ק״מ במרתון תל אביב 2027.

Kotlin Multiplatform + Compose Multiplatform לאנדרואיד ולאייפון. הממשק בעברית ובכיוון RTL, עם תוכנית האימונים הרשמית של 5 שבועות, אינטרוולי הליכה/ריצה חיים, GPS, סיכום מסלול, היסטוריה, שיתוף ולוח צוות.

## מה יש באפליקציה

- תוכנית 5 השבועות מהפוסטר של ביוביט, כולל חימום ושחרור של 5 דקות וטיפים לאימון
- מסך אימון חי עם החלפת צבע לפי שלב: חימום, ריצה, הליכה, שחרור
- מעקב GPS, מהירות ממוצעת וקצב בנפרד לריצה ולהליכה
- מפת מסלול ב-Compose Canvas, היסטוריה מקומית ושיתוף עם תמונת מסלול, קישור לאתר וללוח המובילים: `https://biobeat-run.vercel.app/#leaderboard`
- מוטיבציה: ספירה לאחור למרתון, רצף, 10 הישגים, אתגר שבועי ועידוד קולי
- כניסה עם אימייל ארגוני `@bio-beat.com` וקוד אימות, שחזור פרופיל ואימונים בהתקנה מחדש, ועריכת פרופיל מתוך האפליקציה
- לוח חברתי מול `https://biobeat-run-api.vercel.app` עם עבודה גם במצב לא מקוון, פודיום למובילים ואתגר ק״מ שבועי
- מהירות חיה לפי חלון מקומי של כ־6 שניות, עם סינון רעש GPS בעמידה במקום
- יצירת אימונים מותאמים וריצה חופשית אחרי סוף התוכנית
- ממשק בהיר ומרווח, כפתורי חזרה בראש המסך, מדדי אימון ברשת 2×2, והנחיות קוליות באנגלית
- מצב לילה עם בחירה לפי המכשיר, מצב יום או מצב לילה, כולל מתג מהיר בראש המסך
- מבחר אווטארים מגוון, כולל רצות וספורטאיות, עם שמירה מלאה של האווטארים הקיימים

## הרצה

דרישות: JDK 17+, Android SDK 36.

```bash
./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug :composeApp:assembleRelease
```

ה-APK נוצר ב:

- `composeApp/build/outputs/apk/debug/composeApp-debug.apk`
- `composeApp/build/outputs/apk/release/composeApp-release.apk`

Application ID: `com.biobeat.run`

## iOS

פתחו את `iosApp/iosApp.xcodeproj` ב-Xcode. ה-workflow `.github/workflows/build-ios-ipa.yml` בונה IPA לא חתום להפצה פנימית בלי App Store.

Bundle ID: `com.biobeat.run`
