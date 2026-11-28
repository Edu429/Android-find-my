# BLE Finder: build the APK in the cloud (no Android Studio)

1. On github.com, create a new repository (e.g. ble-finder). Public or private both work.
2. Upload everything in this folder to it, keeping the structure, including the hidden .github folder.
   Tip: if the .github folder won't upload, click Add file > Create new file, type
   .github/workflows/build.yml as the name, and paste the contents of that file.
3. Open the repo's Actions tab. The "Build APK" workflow starts by itself (about 3-6 minutes).
   If it doesn't, open the workflow and click Run workflow.
4. When it shows a green tick, open the run and download "ble-finder-apk" under Artifacts.
5. Unzip it, copy app-debug.apk to your phone (USB, Drive, WhatsApp), tap it and allow
   "Install unknown apps". Then open BLE Finder and follow the usage guide.
