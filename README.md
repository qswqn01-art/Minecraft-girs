# Amazon: Open World Survival — Girs prototype

Android 3D survival-game prototype built with Kotlin and OpenGL ES 3.0.

## Current prototype
- Procedural block terrain rendered in 3D.
- Third-person camera with drag-to-look.
- Touch movement joystick, jump, sprint toggle, and interaction buttons.
- Basic block interaction (mine/place).
- Landscape full-screen gameplay HUD.

## Important status
This is an early playable-engine prototype, not yet a finished realistic Amazon survival game. It does not yet contain realistic imported PBR textures, detailed character/enemy models, enemy AI, combat animations, quests, inventory/crafting, save system, or full physics. The current terrain is still voxel-based. These systems require further development and device testing.

## Build
Use Android SDK 35, JDK 17, and Gradle 8.9:
`gradle --no-daemon assembleDebug`

GitHub Actions builds a debug APK on pushes to `main`. Open the Actions tab and download the `Minecraft-Girs-0.2-debug` artifact after a successful run.
