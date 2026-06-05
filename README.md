# 玉山銀行 員工座位安排系統

人資部門使用的員工座位安排系統。採三層式架構，後端依需求分為展示層、業務層、資料層與共用層，所有資料存取皆透過 Stored Procedure，並以 Transaction 確保多表異動一致性。

---

## 一、技術棧

| 層 | 技術 |
|----|------|
| Web Server（展示） | Vue.js 3 + Vite，由 Nginx 提供靜態檔並反向代理 API |
| Application Server（應用） | Spring Boot 3.2 (Java 17)，RESTful API，Maven 建置 |
| Database（資料） | MySQL 5.7（utf8mb4 / utf8mb4_general_ci），透過 Stored Procedure 存取 |
| 容器化 | Docker / Docker Compose |

---

## 二、快速啟動（Docker）

只需安裝 Docker Desktop，於專案根目錄執行：

```bash
docker compose up --build
```

啟動完成後：

| 服務 | 位址 |
|------|------|
| 前端畫面 | http://localhost:8088 |
| 後端 API | http://localhost:8080/api/seats |
| 資料庫 | localhost:**3307**（對應容器內 3306；帳號 `seating_app` / 密碼 `seating_pass`） |

> 資料庫對外埠刻意改為 **3307**，避免與本機原生 MySQL/MariaDB 的預設 3306 衝突。容器之間仍以內部網路 `db:3306` 連線，故後端不受影響；以 GUI 工具連線時請指定 3307。

> 首次啟動時，MySQL 會自動執行 `DB/` 內的 `01_DDL.sql → 02_stored_procedures.sql → 03_DML.sql`，完成建表、建立 Stored Procedure 與載入種子資料。

> **Apple Silicon（arm64）**：`mysql:5.7` 官方映像僅提供 amd64，故 `docker-compose.yml` 已為 db 服務標註 `platform: linux/amd64`，於 M 系列晶片上以模擬方式執行，無需額外設定。

停止並清除（含資料庫 volume）：

```bash
docker compose down -v
```

---

## 三、操作說明

1. 進入畫面後會以顏色標示各樓層座位：**灰=空位**、**紅=已佔用（顯示員編）**、**綠=本次新指派（請選擇）**。
2. 從下拉選單選擇員工（員編固定 5 碼）。
3. 點選**空座位**即指派該員工（座位轉為綠色）；一位員工只能佔一個座位，若該員工原本已有座位會自動移轉。
4. 點選**已佔用座位**即清除為空位。
5. 按 **[送出]**，後端在單一交易內將座位寫入資料庫並記錄異動，畫面重新整理為最新狀態。

---

## 四、後端分層架構

```
com.esun.seating
├── presentation   展示層：SeatController（REST）、dto（請求/回應物件、輸入驗證）
├── business       業務層：SeatService / SeatServiceImpl（業務規則、模型轉換、組裝 JSON）
├── data           資料層：SeatDao / SeatDaoImpl（SimpleJdbcCall 呼叫 Stored Procedure）
└── common         共用層：ApiResponse、GlobalExceptionHandler、XssFilterConfig、model
```

> 維運：另透過 Spring Boot Actuator 提供 `/actuator/health` 健康檢查端點，供容器 healthcheck 判斷服務是否就緒。

---

## 五、RESTful API

| 方法 | 路徑 | 說明 |
|------|------|------|
| GET | `/api/seats` | 取得各樓層座位（含佔用員工） |
| GET | `/api/employees` | 取得員工清單（下拉選單用） |
| POST | `/api/seats/save` | 儲存座位安排 |
| GET | `/actuator/health` | 服務健康檢查（供容器 healthcheck 使用） |

`POST /api/seats/save` 請求格式（`assignments` 代表送出後期望的完整座位狀態，未列出的員工視為未佔位）：

```json
{
  "assignments": [
    { "empId": "12006", "floorSeatSeq": 3 },
    { "empId": "16142", "floorSeatSeq": 7 }
  ]
}
```

---

## 六、資料庫

DDL / DML / Stored Procedure 皆置於 `DB/` 資料夾：

- `01_DDL.sql`：`Employee`、`SeatingChart`，並額外建立 `SeatChangeLog`（座位異動紀錄）。
- `02_stored_procedures.sql`：
  - `sp_get_seating_chart`：查詢座位（LEFT JOIN，空位也回傳）。
  - `sp_get_employees`：查詢員工。
  - `sp_save_seating(JSON)`：核心交易，在單一 Transaction 內清空並重排座位，並寫入異動紀錄。
- `03_DML.sql`：對應範例畫面的 16 個座位與員工種子資料。

### 交易（Transaction）設計

`sp_save_seating` 全程包在 `START TRANSACTION … COMMIT` 內，並設定 `EXIT HANDLER FOR SQLEXCEPTION` 於發生例外時 `ROLLBACK`。流程：
1. 快照目前座位狀態至暫存表。
2. 將所有員工座位清空（避免換位時違反唯一鍵）。
3. 依 JSON 逐筆指派座位。
4. 比對前後差異，將異動寫入 `SeatChangeLog`。

因此 `Employee` 與 `SeatChangeLog` 兩表的異動屬同一筆交易，任一步驟失敗即整筆回滾，不會資料錯亂。

### 編碼（Charset）與排序規則（Collation）設計

全庫上下統一使用 **`utf8mb4` / `utf8mb4_general_ci`**：資料庫預設、每張資料表、以及連線與 JSON 函式回傳值皆為同一個 collation，因此 `sp_save_seating` 內將 JSON 取出的員編與 `EMP_ID` 欄位比對時，不會發生 collation 混用錯誤（`ERROR 1267 Illegal mix of collations`）。

> 選用 MySQL **5.7** 的關鍵原因：其 `utf8mb4` 的原生預設 collation 即為 `utf8mb4_general_ci`，連線（`SET NAMES utf8mb4`）與 JSON 函式都自然採用它，與資料表完全一致。相對地，MySQL 8.0 的連線預設會被強制為 `utf8mb4_0900_ai_ci`（且不受 `--collation-server` 影響），與 `general_ci` 欄位混用即會觸發上述錯誤。

### MySQL 5.7 部署注意事項（已於設定處理）

由於採用 5.7，`docker-compose.yml` 與後端連線字串已針對其與 8.0 的兩處差異做設定，使用者**無需額外處理**：

| 設定 | 位置 | 目的 |
|------|------|------|
| `--character-set-client-handshake=FALSE` | `docker-compose.yml`（db `command`） | 5.7 的 client/connection 預設仍是 `latin1`；不強制會在初始化匯入 `03_DML.sql`（UTF-8 中文）時被當 latin1 解讀而**雙重編碼成亂碼**。此旗標令所有連線一律改用 server 的 utf8mb4。 |
| `noAccessToProcedureBodies=true` | `application.yml`（JDBC URL） | 5.7 將 SP 參數 metadata 放在 `mysql.proc`，而應用帳號 `seating_app` 僅有 `seating.*` 權限、無法讀取；此旗標令驅動跳過 metadata 探測（DAO 已顯式宣告參數），避免呼叫 SP 時拋出 `User does not have access to metadata`。 |

> 另：5.7 官方映像僅有 amd64，故 db 服務標註 `platform: linux/amd64`（見[第二節](#二快速啟動docker)），於 Apple Silicon 以模擬執行。

---

## 七、資安防護

- **SQL Injection**：所有 DB 存取皆透過 Stored Procedure，參數以 `SimpleJdbcCall` 繫結（PreparedStatement）傳入，無字串拼接 SQL。
- **XSS**：
  - 後端以 Bean Validation 嚴格驗證輸入（員編 `^\d{5}$`、座位序號為正整數、清單筆數上限）。
  - `XssFilterConfig` 對請求參數做 HTML escape（縱深防禦）。
  - 前端 Vue 文字插值預設自動 escape，且全程未使用 `v-html`。
  - Nginx 加上 `Content-Security-Policy`、`X-Content-Type-Options`、`X-Frame-Options`、`X-XSS-Protection` 等資安標頭。
- **錯誤處理**：`GlobalExceptionHandler` 統一攔截驗證錯誤、JSON 解析錯誤、業務例外、資料完整性衝突與未預期錯誤，分別對應 400 / 409 / 500，且不向前端洩漏底層堆疊訊息；未預期錯誤（500）對外僅回傳通用訊息，但會在 server log 記錄完整堆疊以利排查。
- **資源保護**：限制 HTTP 標頭與請求本文大小，降低異常巨量 payload 的影響。

---

## 八、測試與品質保證

測試分為三類，並透過 GitHub Actions（`.github/workflows/ci.yml`）於每次 push / PR 自動執行。

### 後端 — 單元測試（不需 Docker）

以 JUnit 5、Mockito、MockMvc 撰寫，涵蓋業務規則與 Web 層：

- `ApiResponseTest`：統一回應格式的工廠方法。
- `SeatServiceImplTest`：業務層規則（員工 / 座位重複指派擲出例外、模型轉換、JSON 組裝、空清單處理），以 Mockito 模擬資料層。
- `SeatControllerTest`（`@WebMvcTest`）：路由、輸入驗證（員編須 5 碼、座位序號須正整數、JSON 格式錯誤）、以及例外對應的 HTTP 狀態碼（業務例外 400、完整性衝突 409、未預期錯誤 500）。

```bash
cd backend
mvn test          # 執行單元測試，並於 target/site/jacoco 產生覆蓋率報告
```

### 後端 — 整合測試（需 Docker）

`SeatRepositoryIT` 以 **Testcontainers** 啟動真實的 MySQL 5.7（與正式部署同版本），並掛載與正式部署**完全相同**的 `DB/` 指令稿，真實驗證 Stored Procedure 與交易：

- 三支 Stored Procedure 可正確執行，座位 / 員工查詢結果與範例一致。
- `sp_save_seating` 可正確重指派、兩兩互換座位（先清空再指派以避免唯一鍵衝突）。
- 多表異動（`Employee` + `SeatChangeLog`）於單一交易內完成。
- 違反唯一鍵時 `EXIT HANDLER` 觸發 `ROLLBACK`，資料維持一致（交易原子性）。

```bash
cd backend
mvn verify        # 執行單元測試 + 整合測試（需本機有 Docker）
```

### 前端 — 單元測試

核心座位邏輯抽離至純函式模組 `src/lib/seatLogic.js`，以 **Vitest** 完整測試（座位狀態判定、一位員工只能一個座位的換位規則、組裝送出資料、純函式不可變性）：

```bash
cd frontend
npm install
npm run test          # 執行 Vitest
npm run test:coverage # 含覆蓋率
```

---

## 九、本機開發（不使用 Docker，選用）

```bash
# 1. 啟動一個本機 MySQL，依序執行 DB/ 內三支 SQL

# 2. 後端
cd backend
mvn spring-boot:run    # 預設連 localhost:3306/seating

# 3. 前端
cd frontend
npm install
npm run dev            # http://localhost:5173，/api 自動代理至 8080
```

---

## 十、專案結構

```
esun-seating-system/
├── docker-compose.yml          三服務編排（db / backend / frontend，含 healthcheck）
├── .github/workflows/ci.yml    CI：後端 mvn verify + 前端 Vitest
├── DB/                         01_DDL → 02_stored_procedures → 03_DML
├── backend/
│   ├── pom.xml                 含 actuator、Testcontainers、JaCoCo、Failsafe
│   └── src/
│       ├── main/java/com/esun/seating/   presentation / business / data / common
│       └── test/java/com/esun/seating/
│           ├── common/ApiResponseTest.java
│           ├── business/SeatServiceImplTest.java
│           ├── presentation/SeatControllerTest.java
│           └── data/SeatRepositoryIT.java   （Testcontainers 整合測試）
└── frontend/
    ├── package.json
    ├── vitest.config.js
    └── src/
        ├── components/SeatingChart.vue      畫面（呼叫純邏輯）
        ├── lib/seatLogic.js                 核心邏輯（純函式）
        └── lib/seatLogic.test.js            Vitest 測試
```

