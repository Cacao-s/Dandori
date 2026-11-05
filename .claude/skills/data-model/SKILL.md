---
name: data-model
description: 資料模型設計 - 依正式產品規格與畫面需求設計資料結構、關係與推算規則。當需要設計資料結構時使用。
disable-model-invocation: true
allowed-tools: Read Edit Write
---

# 資料模型設計

做法遵守 `docs/dev-handbook.md`。

先讀取：`docs/product/`、`docs/tech-decisions.md`（資料庫選型）、`docs/design.md`（各畫面要顯示的資料與「交給下一階段」）、`docs/data-model-qa.md`（若存在）。

## 設計原則（依 tech-decisions 調整）

1. **金錢與庫存異動只新增、不覆蓋**：用流水帳記錄每一次變動；更正也新增一筆反向紀錄。
2. **餘額、庫存量由流水帳算出**；若為效能快取，要寫清楚怎麼重建。
3. **主鍵用 UUID**，可修改的資料保留最後修改時間，刪除用軟刪除。
4. **金額用整數**（最小貨幣單位），不存浮點數。
5. **系統產生的文字存代碼**，顯示時再翻譯；使用者輸入照原文存。
6. **敏感資料**（密碼、驗證碼）只存加鹽雜湊。
7. **Schema 有版本號**，由 migration 管理。
8. **描述規則，不預設紀錄形式**：規格推不出答案就提問，不自行決定。

## 問題怎麼提

寫進 `docs/data-model-qa.md`，題號 `DQ-xx`，格式照 dev-handbook。答案改變產品規則時同步更新 `docs/product/`。

## 執行步驟

1. **識別實體**：從產品規格逐節識別，不沿用舊清單；有疑義先提問
2. **定義關係**：文字描述 1:N、N:N
3. **設計 Schema**：欄位、型別、可空性、預設值、索引、外鍵、代碼允許值
4. **推算規則**：各數值怎麼從流水帳算出（例如訂單金額、折扣、庫存量）
5. **預留下一 Phase**：寫明這份 Schema 怎麼支撐 roadmap 上的下一步

## 完成後

寫入 `docs/data-model.md`，更新 `docs/progress.md`。
