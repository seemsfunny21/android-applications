const fs = require('fs');
const manifest = fs.readFileSync('app/src/main/AndroidManifest.xml', 'utf8');
const gradle = fs.readFileSync('app/build.gradle.kts', 'utf8');
const settings = fs.readFileSync('settings.gradle.kts', 'utf8');
const main = fs.readFileSync('app/src/main/java/com/seemsfunny/applications/MainActivity.kt', 'utf8');
const checks = [
  ['Suite manifest has no Health Connect permissions', !/android\.permission\.health\./.test(manifest)],
  ['Suite app module has no Health Connect SDK dependency', !/health\.connect|connect-client/.test(gradle)],
  ['Activity feature is not included in the Suite Gradle project', !settings.includes('include(":feature:activity")')],
  ['Suite opens the independent Activity package as an external APK', main.includes('getLaunchIntentForPackage("gr.seemsfunny.activitybridge")')],
  ['Suite keeps the independent Activity APK download fallback', main.includes('https://github.com/seemsfunny21/applications/releases/download/latest/activity.apk')]
];
let failed = 0;
for (const [name, ok] of checks) { console.log((ok ? 'PASS ' : 'FAIL ') + name); if (!ok) failed++; }
if (failed) process.exit(1);
console.log(checks.length + ' Suite separation checks passed.');
