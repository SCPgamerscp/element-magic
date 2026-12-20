# Element Magic (Standalone Magic-Only Port)

`SCPgamerscp/magicboss` から**魔法要素のみ**を抽出・移植した Minecraft Forge 1.20.1 用アドオン Mod です。
ボスエンティティ、ボスBGM、専用アイテム/リング、カスタムエンチャント、GeckoLib / Curios 依存をすべて取り除き、Iron's Spells 'n Spellbooks の魔法・エフェクト・弾幕・演出のみを収録しています。

## 動作要件
- Minecraft `1.20.1`
- Forge `47.2.0` 以上
- **Iron's Spells 'n Spellbooks**（必須）

## 収録内容
- **全78種（新魔法「レールガン」含む）のオリジナル魔法**（攻撃・弾幕・東方系スペルカード・時止め・バフ/デバフ・ユーティリティ）
- **全24種のカスタムモブエフェクト**
- **魔法専用エンティティ / レンダラー / クライアント演出 / 効果音（アビスブラスト）**
- **専用 Mixin 2種**（`PlayerMixin`: アルティメットイーター満腹食事、`CreeperHeadProjectileMixin`: チェインチェインクリーパー連鎖）
- 日本語 (`ja_jp.json`) / 英語 (`en_us.json`) ローカライズ完備

## 導入方法
ビルド済みの `elementmagic-1.0.0.jar` を、Iron's Spells 'n Spellbooks と一緒に Minecraft の `mods` フォルダに入れて起動してください。

## ソースからのビルド方法
```bash
./gradlew build
```
ビルド成果物は `build/libs/elementmagic-1.0.0.jar` に出力されます。
