# ShadeRegen
資源ワールド向け、ワールド再生成プラグイン

## 特徴
- 別プロセスでワールド生成するので、サーバーティックを全く止めない
- 事前に生成しておくことで一瞬でワールドを切り替えできる
- スポーン地点に Schematic を配置したり、ポータルやホログラムを再配置できます
- 再生成時にオフラインだったプレイヤーも安全な場所へ退避可能 (1.14 以上のみ)

### できないこと
- ワールドのシード値やゲームルールの保持
- プラグインによる生成処理の介入
- 比較的生成に時間がかかる

### TODO
- Chunky との組み合わせに対応する

## 前提
- Spigot 1.13 以上
- [Multiverse-Core](https://github.com/multiverse/multiverse-core) (v4~5 まで対応)
- [KyoriAdventureLib](https://github.com/Necnion8/KyoriAdventureLib) (Paper 1.16.5 以降なら不要)
- [WorldEdit](https://github.com/enginehub/worldedit) (オプション。v7.x)
- [WorldGuard](https://github.com/enginehub/worldguard) (オプション。v7.x)
- [Multiverse-Portals](https://github.com/multiverse/multiverse-portals) (オプション。v4~5)
- [HolographicDisplays](https://github.com/filoghost/HolographicDisplays) (オプション。v3.x)
- [DecentHolograms](https://github.com/DecentSoftware-eu/DecentHolograms) (オプション。v2.10.x)
- [AdHome](https://github.com/Necnion8/AdHome) (オプション。v1.3.x)
