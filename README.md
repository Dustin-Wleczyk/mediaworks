# mediaworks for NeoForge 26.3

**Unofficial port for Minecraft 26.3, NeoForge 26.3.0.98 through 26.3.0.102 and Java 25.** All credit for the original project goes to its original owners, authors and credited contributors. [Original project](https://github.com/artynova/mediaworks) · [Pinned source and original notices](https://github.com/artynova/mediaworks/tree/f7c45ee52c1119711dad9b71006444b3e43d7d7b)

Please do not open pull requests on this fork. Send proposed changes for the original project to its maintainers under their contribution rules. Report problems specific to the NeoForge 26.3 port in this fork’s issue tracker when enabled. See the original material below for its authors, artist, translation, and contributor credits and relative asset links. Recorded attribution: Hunter and artynova (license holders named in the upstream README).

## Build the port

From the root of a local checkout of the `neoforge-26.3` branch, use JDK 25 and the Gradle wrapper in `port/`. Guide conversion also uses Python 3. The first build needs network access for the wrapper, plugins and ordinary Gradle dependencies.

Set `HEXPORT_MAVEN` to a Maven directory containing the exact paths and SHA-256 values in the [build-input lock](port/dependency-lock.json). Use the pinned Hex Casting JAR and POM and any additional files listed for this project. The historical HexPort-produced artifacts are currently available through the local build-input kit. A fresh checkout needs access to those exact files before it can build.

```sh
cd port
./gradlew "-PhexLocalMaven=${HEXPORT_MAVEN:?Set HEXPORT_MAVEN to the extracted maven directory}" :jar
```

In Windows PowerShell, run `cd port` followed by `.\gradlew.bat "-PhexLocalMaven=$env:HEXPORT_MAVEN" :jar`. The gameplay JAR appears in `port/build/libs/` relative to the repository root. Copy that JAR and its required mods into a fresh NeoForge 26.3.0.98 through 26.3.0.102 profile’s `mods/` directory.

### Required runtime dependencies

- Hex Casting `[1.0.0]`
- Kotlin for Forge `[6.4.0,)`
- GeckoLib `[5.5.7]`

### Optional runtime integrations

MoreIotas `[0.1.2+26.3.1]`

### Pinned local build and verification inputs

- `at.petrak.hexcasting:hexcasting:1.0.0+26.3.r34.e4eb6b46ee9b` (pinned-base)
- `maven.modrinth:geckolib:5.5.7` (mediaworks-runtime)
- `org.hexcasting.addons.fixture:moreiotas:0.1.2+26.3.1.r34.b22010d34be5` (mediaworks-runtime)

## Notices

The port uses the LGPLv3 text in the upstream [LICENSE.md](LICENSE.md) and retains the original credits to Hunter and artynova. The original `modLicense=MIT` metadata remains in the upstream build files. The original acknowledgements, sound credits and MPL notice are retained. [Port provenance](port/PORT-SOURCE.json)


## Original upstream documentation

# Mediaworks

A [Hex Casting](https://github.com/gamma-delta/HexMod) addon with miscellaneous additions and quality-of-life
improvements, aiming to diversify the Hex Casting experience.

## Not currently maintained

Active development may resume at some point, but until then the repository will be archived and there will be no updates or bugfixes.

If you are interested in porting any of the mod's features to newer versions, you may do so. Just don't forget to add some sort of attribution for the code if you end up using it, as per the license.

## License

This project is licensed under the GNU Lesser General Public License v3.0. The license holders are:

- Hunter
- artynova

## Credits

- The [Hex Casting](https://github.com/gamma-delta/HexMod) mod, of course.
- The [Spirit Walker](https://github.com/BasiqueEvangelist/SpiritWalker) mod. Basic clientside "freecam" functionality
  of Astral Projection is greatly inspired by their implementation, and uses some of their code as a reference.
- The [Perspective](https://github.com/MCLegoMan/Perspective) mod. Astral Projection shader implementation here is
  loosely based on their "grayscale" super secret setting implementation.
- The [Extensible Enums](https://github.com/Fuzss/extensibleenums) library. Fabric version of the mod uses it to add the
  custom enchantment target to the Featherweave Cloak.
- Base Minecraft. The mod uses two sounds from
  it, [Soulsand Valley Whisper 1](https://minecraft.fandom.com/wiki/Ambience) for astral ambience (slightly modified to
  loop better) and [Ender Eye Death 2](https://minecraft.fandom.com/wiki/Category:Eye_of_ender_sounds) for projection
  end.
- Developers of the [HexDoc template](https://github.com/hexdoc-dev/hexdoc-hexcasting-template) for Hex Casting addons.

## Build inputs from public sources

To prepare the locked dependencies from public sources, use the [Hex Casting bootstrap](https://github.com/Dustin-Wleczyk/HexMod/blob/neoforge-26.3/port/README.md#build-from-source) with this port and its producer checkouts. Pass its Maven directory to the documented wrapper command.
