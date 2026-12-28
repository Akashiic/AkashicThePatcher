#!/usr/bin/env bash
# Downloads the third-party build/gate inputs of beta.38+ into <dir> and checks every SHA-256.
# They are never committed (see docs/PROVENANCE.md); this list pins the exact files the builds were audited with.
#   tools/ci/fetch_build_libs.sh <dir>
set -euo pipefail
DIR=${1:?usage: fetch_build_libs.sh <dir>}
mkdir -p "$DIR"
MC=https://libraries.minecraft.net
CENTRAL=${MAVEN_CENTRAL:-https://repo.maven.apache.org/maven2}  # override with a mirror if Central is unreachable
GTNH=https://nexus.gtnewhorizons.com/repository/public/com/github/GTNewHorizons
while read -r name sha url; do
  [ -z "$name" ] && continue
  if [ ! -f "$DIR/$name" ] || ! echo "$sha  $DIR/$name" | sha256sum -c --status; then
    curl -fsSL -A fetch-build-libs --retry 4 --retry-delay 3 -o "$DIR/$name" "$url" || { echo "download failed: $url" >&2; exit 1; }
  fi
  echo "$sha  $DIR/$name" | sha256sum -c --quiet
done <<LIST
launchwrapper-1.12.jar 57f402b626d16cc2705bf2a37add7adbb074f0ca3b3102fa6e23aa303dae682f $MC/net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar
asm-all-5.0.3.jar 09d44e6adddaab9fd89ea3164c439f71c755769fa8d3a940352ab3d2003b98ff $CENTRAL/org/ow2/asm/asm-all/5.0.3/asm-all-5.0.3.jar
log4j-api.jar eb0ca9bdd938f80711152a758d6bc331a8b0d769199d457294dc67ed03f73498 $MC/org/apache/logging/log4j/log4j-api/2.0-beta9/log4j-api-2.0-beta9.jar
log4j-core.jar dcde6033b205433d6e9855c93740f798951fa3a3f252035a768d9f356fde806d $MC/org/apache/logging/log4j/log4j-core/2.0-beta9/log4j-core-2.0-beta9.jar
guava-17.0.jar 8c36a80ea613d0b6b8040a17cf837c5bbe3677bc1b06a058a6c174fdb787ebbc $MC/com/google/guava/guava/17.0/guava-17.0.jar
jopt-simple-4.5.jar 64335a48be6b142a7d0c13ec5c82a707857aa58c0234e6eda3eaca0e96eea51b $MC/net/sf/jopt-simple/jopt-simple/4.5/jopt-simple-4.5.jar
asm-9.7.jar adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d $CENTRAL/org/ow2/asm/asm/9.7/asm-9.7.jar
asm-tree-9.7.jar 62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1 $CENTRAL/org/ow2/asm/asm-tree/9.7/asm-tree-9.7.jar
asm-analysis-9.7.jar 7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f $CENTRAL/org/ow2/asm/asm-analysis/9.7/asm-analysis-9.7.jar
asm-util-9.7.jar 37a6414d36641973f1af104937c95d6d921b2ddb4d612c66c5a9f2b13fc14211 $CENTRAL/org/ow2/asm/asm-util/9.7/asm-util-9.7.jar
angelica-2.2.57.jar 7e878477e604aa56f4fb5511eebb1f2e5a6c8b2817cfe90d2018ed53ab269f6d $GTNH/Angelica/2.2.57/Angelica-2.2.57.jar
angelica-2.2.40.jar c91adf2712aa65f8d99f5378a3027f538ab8e027c0b5b2aa261cc632ae937c54 $GTNH/Angelica/2.2.40/Angelica-2.2.40.jar
angelica-2.2.37.jar 2125183d9f3c11a401be61e6273e1e813a51e41d892ba035b99cdfdb83e2677b $GTNH/Angelica/2.2.37/Angelica-2.2.37.jar
angelica-2.2.23.jar a7b82ca3a193f6737ebb36650f7287b883cf6985a30608c8fed0a6a9c1d4a5f0 $GTNH/Angelica/2.2.23/Angelica-2.2.23.jar
angelica-2.2.18.jar 563d907f3035aedc7761be0f882674d6e736b63c5860e126e7af7df0d9f15c50 $GTNH/Angelica/2.2.18/Angelica-2.2.18.jar
necrotempus-2.0.0.jar d220dad5f270b99fd6ad8a42dcdb1d092eb97412f5c4d888aa072ea3fecc374c https://github.com/CrucibleMC/NecroTempus/releases/download/v2.0.0/necrotempus-2.0.0.jar
necrotempus-2.1.0.jar a34a021fb88a4d3ef1806a9304e1a507ee1535e0e8203d1f5ef43bac4b842b9a https://github.com/CrucibleMC/NecroTempus/releases/download/v2.1.0/necrotempus-v2.1.0.jar
+unimixins-all-1.7.10-0.3.1.jar ad0ea4f92daf7bf7ec5c10e16258425e47929126954aea5d80df69ce26cd7318 https://github.com/LegacyModdingMC/UniMixins/releases/download/0.3.1/+unimixins-all-1.7.10-0.3.1.jar
asm-commons-9.7.jar 389bc247958e049fc9a0408d398c92c6d370c18035120395d4cba1d9d9304b7a $CENTRAL/org/ow2/asm/asm-commons/9.7/asm-commons-9.7.jar
mcp_stable-12-1.7.10.zip 83d303a80071582cd07d41b35aa77c178d609a27c69c8472b794636eb50905b0 https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp_stable/12-1.7.10/mcp_stable-12-1.7.10.zip
coretweaks-0.3.4.7-GTNH.jar 89c117aeee723df3a31d8d341626e7d080b78e50e23564c889e59b198f9bde9b $GTNH/CoreTweaks/0.3.4.7-GTNH/CoreTweaks-0.3.4.7-GTNH.jar
fastutil-core-8.5.12.jar f31c20f5b06312f3d5e06e6160a32e274d819aa6cebf27528b26b6b5c0c1df19 $CENTRAL/it/unimi/dsi/fastutil-core/8.5.12/fastutil-core-8.5.12.jar
lwjgl-2.9.1.jar c118f8d84313980f79e1e7f7ae4b14b10c2f20c77ea4a1c29f6f0b02bc139077 $MC/org/lwjgl/lwjgl/lwjgl/2.9.1/lwjgl-2.9.1.jar
AgriCraft-1.7.10-1.5.0.jar b1d847e0b3ef0286dcf40b5793e7a7057af79740d83797f70d45b9906f1af102 https://mediafilez.forgecdn.net/files/2284/130/AgriCraft-1.7.10-1.5.0.jar
immersivepetroleum-0.1.0-alpha.10-catalyst-wip-1ec598d.jar d5065d03a3e4ea65b518e523a5809161c486ccd4ad5c456ffc91a9770ce1c72c https://github.com/Akashiic/ImmersivePetroleum/releases/download/1.7.10-0.1.0-alpha.10-catalyst-wip-1ec598d/immersivepetroleum-0.1.0-alpha.10-feature-catalyst-refinery-20260915T1300.24%2B1ec598dd1c-dirty.jar
BaublesExpanded-2.2.22-GTNH.jar beb573d425a583c8cec1ee6e19815cdcff44d1e8982fc2ed3ff140f86b2e8e99 $GTNH/Baubles-Expanded/2.2.22-GTNH/Baubles-Expanded-2.2.22-GTNH.jar
BaublesExpanded-2.2.26-GTNH.jar 554624dd865489d852dd463abe17cebc546961f1a288a78f5712aeb6d8253d8d $GTNH/Baubles-Expanded/2.2.26-GTNH/Baubles-Expanded-2.2.26-GTNH.jar
gtnhlib-0.11.54.jar 61340948f200ce52f210380ec00ec763fe867fac10c6342743e04c1688e85039 $GTNH/GTNHLib/0.11.54/GTNHLib-0.11.54.jar
joml-1.10.5.jar cac9f22f83a7aa33eebda73c16ff5261e3cb4911b6bafcf4c79ea486099d0c9a $CENTRAL/org/joml/joml/1.10.5/joml-1.10.5.jar
lwjgl3ify-3.1.2-forgePatches.jar f2d6c5ea99db1dce1644548bd59ecda4eb6724a4489e20305453675ab39b597a https://github.com/GTNewHorizons/lwjgl3ify/releases/download/3.1.2/lwjgl3ify-3.1.2-forgePatches.jar
soundsystem-20120107.jar 2882d64550240dd0c026724da664d9f97ef205c91d6a85273d10790d88608f34 $MC/com/paulscode/soundsystem/20120107/soundsystem-20120107.jar
librarylwjglopenal-20100824.jar 107d11509f6af59b8c2ba23df828bc5d3c4e067b58f3d858c7deb90ca5308f84 $MC/com/paulscode/librarylwjglopenal/20100824/librarylwjglopenal-20100824.jar
codecjorbis-20101023.jar 6c4b4e50e608763564afa1bde2d25ece9dd715e7c9129540faa1faded4896506 $MC/com/paulscode/codecjorbis/20101023/codecjorbis-20101023.jar
LIST
echo "FETCH_BUILD_LIBS OK $(ls "$DIR" | wc -l) files in $DIR"
