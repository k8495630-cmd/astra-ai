संपूर्ण Hindi Setup, Deployment और APK Build Guide
चरण 1: Firebase और Google Cloud Setup
1. Firebase Console में नया प्रोजेक्ट बनाएँ (Astra AI):
Authentication चालू करें (Email/Password या Phone/Anonymous Sign-in)।
Firestore Database और Firebase Storage चालू करें और deploy/firestore.rules तथा deploy/storage.rules लागू करें।
Android ऐप (com.astra.ai) जोड़ें और google-services.json डाउनलोड करके android-app/app/google-services.json में रखें।
2. Google Cloud Secret Manager में दो secrets जोड़ें:
GEMINI_API_KEY: आपकी Google AI Studio / Gemini API key।
OTP_ENCRYPTION_KEY: Python में from cryptography.fernet import Fernet; print(Fernet.generate_key().decode()) चलाकर जनरेट की गई 32-byte key।
चरण 2: Backend और Cloud Browser Deploy करना
export GCP_PROJECT_ID="your-project-id"
chmod +x deploy_gcp.sh
./deploy_gcp.sh
Deployment के बाद मिलने वाले Cloud Run URL को android-app/app/build.gradle.kts में BACKEND_BASE_URL के अंदर अपडेट करें।
cd backend
pytest -v
चरण 3: Release APK Build करना (बिना भारी स्थानीय मशीन के भी संभव)
GitHub Actions से (सबसे आसान): इस पूरे प्रोजेक्ट को अपने GitHub repository में push करें। Actions टैब में जाकर Build Astra AI Release APK workflow चलाएँ और तैयार AstraAI-Release-APK डाउनलोड करें।
Android Studio / CLI से: cd android-app && ./gradlew assembleRelease चलाएँ। Release APK android-app/app/build/outputs/apk/release/ में तैयार हो जाएगी।
7. Website Automation Boundaries & Production Security Checklist
- No CAPTCHA Bypass: CAPTCHA आने पर task WAITING_FOR_USER हो जाता है।
- ALLOWED_AUTOMATION_DOMAINS से केवल अनुमत portals पर automation।
- Zero Phone App Control: कोई AccessibilityService नहीं।
Checklist: Zero client-side secrets; Ephemeral in-memory OTP (Fernet, 180s); Log redaction; Mandatory payment/final action gate (WAITING_FOR_APPROVAL); Per-user isolation & right to erasure (/api/v1/user/data).
