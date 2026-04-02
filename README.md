# DiscordInjekt

Injects a [patch.js](src/main/resources/patch.js.template) into Discord that loads Chrome extensions and blocks YouTube embed ads.

## Usage

### Commands

#### Patch
```
Usage: discord-injekt patch [<options>] <extensions-dir>

Options:
  -d, --discord-dir=<path>  The Discord installation directory
  -y, --assume-yes          Automatically answer yes to all prompts
  -h, --help                Show this message and exit

Arguments:
  <extensions-dir>  The directory containing the extensions to patch into Discord
```

#### Unpatch
```
Usage: discord-injekt unpatch [<options>]

Options:
  -d, --discord-dir=<path>  The Discord installation directory
  -y, --assume-yes          Automatically answer yes to all prompts
  -h, --help                Show this message and exit
```

## Build

```shell
./gradlew build
```

## Credits

- Loading extensions in Discord: [jorikvanveen's discord-extensions](https://github.com/jorikvanveen/discord-extensions)
- YouTube adblocking: [Vencord's YouTube Adblock Plugin](https://github.com/Vendicated/Vencord/tree/main/src/plugins/youtubeAdblock.desktop)
- ASAR packing and unpacking: [Electron](https://github.com/electron/asar)
