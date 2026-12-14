# ভোট সিরিয়াল (Vote Serial)

ভোটার তালিকার বড় PDF ফাইল থেকে মুহূর্তেই নাম বা সিরিয়াল নাম্বার খুঁজে বের করার একটি ১০০% অফলাইন অ্যান্ড্রয়েড অ্যাপ (Kotlin + Jetpack Compose)।

---

## মূল সুবিধাসমূহ (Features)

- **PDF ইম্পোর্ট ও অফলাইন সেভ:** যেকোনো ৩–৪ হাজার বা তার বেশি ভোটারের PDF একবার ইম্পোর্ট করলেই অফলাইনে সংরক্ষিত থাকে।
- **বাংলা বানান-সহনশীল স্মার্ট সার্চ:**
  - যেমন `"বশির"` লিখলে তালিকার সব বশির দেখাবে।
  - `"মোহাম্মদ বশির হোসাইন"` বা `"মোঃ বশির হোসেন"` লিখলে বানানের সামান্য পার্থক্য থাকলেও সঠিক ব্যক্তিটি অটো সবার উপরে (**সেরা অটো মিল**) চলে আসবে।
- **কলাম-সচেতন PDF রিডার:** ২ বা ৩ কলামের নির্বাচন কমিশনের ভোটার তালিকাও আলাদা কলাম বুঝে সঠিকভাবে পড়ে।
- **মূল PDF পাতা ভিউয়ার:** ফলাফলে ট্যাপ করলেই জুমযোগ্য আসল PDF পৃষ্ঠা খুলে যায়।
- **ডেমো ভোটার তালিকা টেস্ট:** PDF না থাকলেও এক ট্যাপে ডেমো তালিকা লোড করে সার্চ টেস্ট করার সুবিধা।

---

## গিটহাবে পুশ করে এক চান্সে লাইভ করার নিয়ম (GitHub CI/CD & Pages)

গিটহাবে আলাদা কোনো থার্ড-পার্টি এক্সটেনশন যোগ করার প্রয়োজন নেই। রিপোজিটরিতে আগে থেকেই `.github/workflows/release-and-pages.yml` এবং `docs/index.html` যুক্ত করা আছে।

### ১. কোড পুশ করুন
`main` বা `master` ব্রাঞ্চে কোড পুশ করলেই স্বয়ংক্রিয়ভাবে:
1. ইউনিট ও রবোলিকট্রিক টেস্ট (`./gradlew :app:testDebugUnitTest`) চলবে।
2. APK বিল্ড হয়ে **GitHub Releases**-এ আপলোড হবে।
3. **GitHub Pages** ডাউনলোড ওয়েবপেজ আপডেট হবে।

### ২. নিজস্ব কীস্টোর সিক্রেট যোগ করা (Signed Release APK-এর জন্য)

প্রথমবার সিক্রেট ছাড়া পুশ করলেও বিল্ড ফেইল না হয়ে ইনস্টলযোগ্য Debug APK রিলিজ হবে। প্রোডাকশন **Signed Release APK** পেতে নিচের ধাপ অনুসরণ করুন:

১. পিসিতে একটি রিলিজ কীস্টোর তৈরি করুন (অবশ্যই `upload` এলিয়াস ব্যবহার করবেন):
```bash
keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

২. কীস্টোর ফাইলটিকে Base64 টেক্সটে রূপান্তর করুন:
- **Linux / macOS:**
  ```bash
  base64 -w 0 my-upload-key.jks
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))
  ```

৩. GitHub Repository-তে গিয়ে **Settings → Secrets and variables → Actions → New repository secret** থেকে নিচের ৩টি Secret যোগ করুন:

| Secret Name | Value |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | উপরের Base64 স্ট্রিং |
| `STORE_PASSWORD` | আপনার কীস্টোরের পাসওয়ার্ড |
| `KEY_PASSWORD` | আপনার `upload` key-এর পাসওয়ার্ড |

### ৩. GitHub Pages চালু করা (লাইভ ডাউনলোড ওয়েবসাইট)
1. আপনার GitHub Repository-তে **Settings → Pages** এ যান।
2. **Build and deployment → Source** থেকে **GitHub Actions** সিলেক্ট করুন।
3. এরপর যেকোনো পুশ বা **Actions → Re-run jobs** দিলেই আপনার লাইভ ওয়েবপেজ (`https://<username>.github.io/<repo>/`) চালু হয়ে যাবে, যেখানে সরাসরি APK ডাউনলোড বাটন থাকবে।

---

## English Quick Setup Guide

1. **No GitHub extensions required** — built-in GitHub Actions, Releases, and Pages handle everything automatically via `.github/workflows/release-and-pages.yml`.
2. **Automated Test Gate:** Every push runs `./gradlew :app:testDebugUnitTest` before building the APK.
3. **Release Signing Secrets:** Add `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` (using key alias `upload`) under **Settings → Secrets and variables → Actions**. If secrets are not set yet, the workflow safely falls back to a Debug APK so your first push still succeeds.
4. **Enable GitHub Pages:** In **Settings → Pages**, set **Source** to **GitHub Actions** to publish the download landing page at `https://<username>.github.io/<repo>/`.
