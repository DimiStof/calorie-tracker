# Calorie Tracker (Android)

Features
- Today tab: daily total calories, step between days, delete entries
- Add food: pick a saved food and type grams (calories calculated), or Quick / manual calories
- Foods tab: saved foods with calories per gram (enter per 100 g or per 1 g), edit and delete
- Meals tab: build a meal from ingredients, see calories per ingredient and the total, add it to any day in one tap
- Scan a label: take a photo of the nutrition panel; text is read on-device (no internet, no account), you confirm the number and basis (per 100 g or per serving) and it saves as a food

## Build the APK

Option A, Android Studio: File > Open this folder, let Gradle sync, then Build > Build APK(s).
Output: app/build/outputs/apk/debug/app-debug.apk

Option B, command line (JDK 17 and Android SDK installed): ./gradlew assembleDebug

Option C, GitHub: push this folder to a repo. The workflow in .github/workflows/build-apk.yml builds the APK;
download it from the run's Artifacts.

Install: copy app-debug.apk to your phone, open it, and allow "install unknown apps" when asked.

Data is stored on the phone only (SharedPreferences).
