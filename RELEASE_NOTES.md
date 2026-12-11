# 0.29.4

- Backup: a backup the app cannot read is no longer written over with fresh defaults; it is tried again on the next start.
- Backup: saving replaces a file left by the uninstalled build, failures are logged (`adb logcat -s IslandBubble`, lines starting `backup:`) instead of crashing, and granting all-files access through Shizuku restores at once.
