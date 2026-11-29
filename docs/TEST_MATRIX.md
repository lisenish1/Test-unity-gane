# Unity Port Kit test matrix

This version is an analyzer, not a game converter.

| Test project | What to verify |
|---|---|
| Karting Microgame | Baseline 3D Windows Player, Data folder, input, asset files |
| Happy Harvest | 2D URP resources, lighting, animation |
| Bunny Blitz | Unity 6 generation and 2D physics assets |
| Mono build | Managed DLL recognition |
| IL2CPP build | GameAssembly.dll and global-metadata.dat recognition |
| Addressables build | Catalog and aa folder recognition |
| Wwise / FMOD build | Audio middleware markers |

Build Windows x86-64 Player from each project and copy the complete output folder to Android. Do not upload commercial game files to a public repository. JSON reports may contain local folder names; remove private paths before sharing.
