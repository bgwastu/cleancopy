# CleanCopy

CleanCopy makes clean copies of images, videos, and links before you share them.

## Screenshots

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/home.png" width="220" alt="CleanCopy home screen">
      <br>
      <sub>Home</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/settings.png" width="220" alt="CleanCopy settings screen">
      <br>
      <sub>Settings</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/history-detail.png" width="220" alt="CleanCopy history detail screen">
      <br>
      <sub>History detail</sub>
    </td>
  </tr>
</table>

## What it does

- Removes identifying metadata from images and videos.
- Cleans tracking parameters and redirect wrappers from links, including X (Twitter), TikTok, Instagram, Threads, Google Maps, Shopee, Tokopedia, YouTube, and shortened links.
- Lets you review cleaned media before copying it or saving it to Downloads.
- Adds an optional Quick Settings tile for fast access.
- Keeps an optional local history of cleaned items.

## Install

Download the latest APK from [GitHub Releases](https://github.com/bgwastu/cleancopy/releases). For update notifications, add this repository to [Obtainium](https://github.com/ImranR98/Obtainium).

## Use it

1. On the home screen, choose **Clean clipboard**, **Photos & videos**, **Camera**, or **Link**. You can also share an image or video from another app to **Clean Media**.
2. The optional Quick Settings tile opens **Camera**, **Photos & videos**, and **Current clipboard**.
3. Review the result. **Cleanup details** lists what was removed.
4. Tap **Share**, or choose **Copy** or **Save**. **Edit** on an image lets you crop, draw, highlight and black out parts; an edited photo is saved at 4096 px at most on its long side. Swipe through a batch and use **Retry failed** if some files couldn't be processed.

**Save** writes to Downloads on Android 10 and later. On Android 8 and 9, choose a location in the system file picker. Copies exported for the clipboard or Sharesheet expire seven days after you last copied or shared them from CleanCopy.

Enable link cleaning in Settings. Short links from Google Maps, share.google, Shopee, Tokopedia, TikTok, Instagram, X (t.co), and YouTube are expanded through a connection. Turn off **Expand short links** to keep them as-is.

Use **Share** to send a video. Most apps, including Telegram, ignore a pasted video; for one that accepts it, choose **Video options** → **Copy video**. Android 8 can't let another app paste a copied file, so CleanCopy offers media copy on Android 9 and later only. Use **Video options** → **Make H.264 copy** if a receiving app cannot play the original format.

### Android profiles

Install CleanCopy in each Work Profile, Private Space, or Android user where you want to use it. Settings, history, and Downloads belong to the profile that runs CleanCopy. Use the system Sharesheet or file picker to select a profile when Android offers that option. From your personal profile, the Sharesheet's **Work** tab lists work apps. Sharing from work to personal is up to the work profile's policy and is often blocked. **Copy** in the work CleanCopy, then **Clean clipboard** in the personal one, can still work. Work policies can restrict sharing and clipboard access. Unlock Private Space to share with apps there.

Quick Settings belongs to the active Android user. You can also launch CleanCopy or share to it from the profile where the file is available.

## Build

```text
./gradlew lintDebug assembleDebug
```

Publish from a `vMAJOR.MINOR.PATCH` tag on `main`. CI checks that the APK's version name matches the tag and uses that version in the published filename.

## License

[MIT](LICENSE) © Bagas Wastu
