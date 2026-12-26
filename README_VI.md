# FAMILY CONTROL — bản thử nghiệm Android 0.2

Ứng dụng Android gốc (Java), dùng chung trên máy bố/mẹ, máy con và Android TV/Google TV. Tiếng Việt.

**Trạng thái bản 0.2:** đã nâng cấp mã nguồn và kiểm tra 28 tình huống logic (13 phiên cấp phép + 15 mất kết nối/khóa một lần). Đã kiểm tra cú pháp Java, XML, JSON, YAML và JavaScript. Chưa có APK do môi trường ChatGPT thiếu Android SDK/Gradle; chưa chạy CI, Firebase thật, Android thật hoặc TV thật. Đây chưa phải bản đã được kiểm định hoặc phát hành Google Play.

## 1. Những tính năng hiện có

- Ghép nối nhiều thiết bị bằng mã dùng một lần, tài khoản Email/Password riêng của bố/mẹ và tài khoản ẩn danh riêng cho từng máy con.
- Cấp từ 1 đến 1440 phút; chọn bắt đầu ngay hoặc sau số phút tùy chọn. Đếm ngược theo thời gian phiên, không phải thời gian màn hình thực tế.
- Cảnh báo 5 phút, 1 phút, hết giờ; lớp chặn màn hình nếu quyền overlay được cấp. Con xin 15/30 phút; bố/mẹ đồng ý hoặc từ chối, cấp phiên hoặc hạn chế ngay từ xa.
- Sau khi nhận phiên, nếu mất mạng thì theo dõi theo đồng hồ đơn điệu, không tự gia hạn. Khi dịch vụ khởi động lại, hạn chế cho đến khi nhận phiên hợp lệ.
- **Mới 0.2:** khôi phục dịch vụ sau khởi động lại/cập nhật (hệ điều hành cho phép); quyền quản trị tùy chọn khóa màn hình một lần khi chuyển từ phiên được phép sang hạn chế; báo trạng thái quyền quản trị, overlay, thông báo; cảnh báo thay đổi quyền khi bố/mẹ đang đồng bộ; báo mất phản hồi trên 2 phút.
- **Mới 0.2:** nút Bảo vệ bảng điều khiển bằng PIN/hình vẽ/mật khẩu khóa màn hình Android của máy bố/mẹ. Không đặt hoặc lưu thêm mật khẩu riêng; chỉ hiệu quả nếu con không biết mã khóa máy bố/mẹ.
- **Mới 0.2:** bố/mẹ có thể gửi lệnh Dừng quản lý; máy con đang online nhận lệnh, bỏ lớp chặn, dừng dịch vụ, xóa cấu hình ghép nối và yêu cầu bỏ quyền quản trị. Kiểm tra trực tiếp đã bỏ quyền trước khi xóa/gỡ app.
- **Mới 0.2 (tùy chọn):** mã Android đăng ký FCM và mã Cloud Functions gửi thông báo đẩy cho bố/mẹ khi con xin thêm giờ, hết giờ. Có chức năng máy chủ kiểm tra offline 5 phút/lần nếu triển khai.
- Không đọc tin nhắn, nội dung màn hình, lịch sử duyệt web, vị trí, danh bạ hay lịch sử ứng dụng.

## 2. Giới hạn cần biết

- Lớp chặn không khóa mọi phần hệ thống Android, không chống gỡ tuyệt đối. Quyền Device Admin (force-lock) chỉ khóa màn hình một lần khi kết thúc phiên/lệnh hạn chế; người biết PIN vẫn có thể mở khóa, lớp chặn tiếp tục nếu quyền còn. Nếu máy không có khóa màn hình bảo mật, app không gọi lockNow. Quyền admin phải được chủ thiết bị xác nhận ở Cài đặt Android và vẫn có thể thu hồi. App không đặt lại mật khẩu, không xóa dữ liệu.
- Nếu cần cuộc gọi khẩn cấp, dùng trình gọi điện khẩn cấp của hệ thống hoặc nút mở trình gọi điện trên lớp chặn; app tạm ẩn lớp chặn tối đa 2 phút. Kiểm tra chức năng này trước khi dùng cho con.
- Khởi động sau reboot là nỗ lực tốt nhất. Force-stop, chế độ tiết kiệm pin tùy hãng, app bị gỡ, quyền bị thu hồi hoặc tình trạng thiết bị ngủ có thể làm dịch vụ không chạy.
- Đồng bộ REST thường mỗi khoảng 5 giây khi dịch vụ tiền cảnh và Internet hoạt động, có thể trễ. Cảnh báo quyền bị tắt hoạt động khi bố/mẹ đang theo dõi và có trạng thái trước/sau; không thể xác định chính xác nguyên nhân mất phản hồi. Cảnh báo không có nghĩa là con cố tình tắt ứng dụng.
- FCM phải được cấu hình và Cloud Functions được triển khai trong dự án của bạn. Bố/mẹ cần thiết bị có Google Play services và đã cấp thông báo. Không đảm bảo gửi tức thời, không đảm bảo khi force-stop/hạn chế OS. Trình kiểm tra máy chủ offline chạy mỗi 5 phút; cảnh báo thường sau 2–7 phút tính từ phản hồi cuối.
- TV Samsung Tizen, LG webOS không cài APK này. Android TV/Google TV có thể không hỗ trợ lớp chặn hoặc quyền quản trị, chỉ hiển thị trạng thái/cảnh báo theo khả năng hệ thống. Không khóa HDMI hay nguồn phát ngoài.
- Không có lịch lặp tuần, giới hạn riêng từng app, theo dõi thời gian màn hình thực tế hoặc tổng thời gian chung giữa thiết bị. Đó là lộ trình 0.3+.

## 3. Tạo APK, không cần Android Studio

Xem HUONG_DAN_TAO_APK_ONLINE.md: đưa thư mục mã nguồn lên GitHub Private, chạy workflow **Build Family Control APK** và tải artifact **FamilyControl-v0.2-APK**. Workflow tự tải Gradle chính thức (đối chiếu SHA-256), dùng Android SDK trên runner, chạy 28 kiểm thử logic, build APK debug và kiểm tra chữ ký. Chỉ có APK nếu workflow kết thúc thành công.

Nếu đã cài Android Studio, có thể chạy Build_APK_Windows.bat trên Windows với SDK Platform 35, Build-Tools 35.0.0 và JDK17/21; tạo FamilyControl-v0.2-debug.apk.

**Nếu đã dùng 0.1:** tên package giữ nguyên, versionCode tăng từ 1 lên 2. Bản debug GitHub có thể dùng khóa ký khác ở mỗi lần build: nếu Android báo không cùng chữ ký, cho phép một phiên trên thiết bị con để bảo trì, tắt/gỡ app cũ trực tiếp, cài bản mới rồi ghép lại. Không gỡ bản có quyền admin trước khi bỏ quyền quản trị. Trước khi nâng cấp cả hai máy, publish Rules 0.2. Không xóa thiết bị khi còn đang bị chặn.

## 4. Firebase dùng cho đồng bộ cơ bản

1. Vào https://console.firebase.google.com/ và tạo dự án riêng cho gia đình, không dùng dự án cơ quan. Không cần Analytics.
2. Project Settings > General: lấy Web API Key (nếu cần thêm một Web app rồi lấy apiKey). Đây không phải mật khẩu quản trị. Không dùng Service Account, private key hoặc database secret.
3. Authentication > Get started > Sign-in method: bật Email/Password và Anonymous. Tab Users > Add user: tạo email/mật khẩu riêng của bố/mẹ. Không chia sẻ mật khẩu.
4. Realtime Database > Create database > Locked mode. Sao chép URL HTTPS gốc của database đúng vùng. Mở tab Rules, dán **toàn bộ database.rules.json phiên bản 0.2**, Publish. Không đặt .read/.write = true ở root.
5. Có thể bắt đầu đồng bộ thường trên gói phù hợp; kiểm tra hạn mức vì dịch vụ có lưu lượng định kỳ. Chưa cần bật FCM/billing nếu chỉ dùng đồng bộ cơ bản.

## 5. Cài và sử dụng trên Android

1. Chuyển FamilyControl-v0.2-debug.apk đã tạo vào từng điện thoại. Android 8.0+ theo cấu hình, chưa xác nhận từng model. Mở APK và chỉ cấp quyền cài nguồn ngoài cho chính APK bạn build; tắt lại sau cài.
2. Máy bố/mẹ: nhập Web API Key, URL Realtime Database và tài khoản bố/mẹ ở 2A. Cấp quyền thông báo. Bấm + Thêm thiết bị, đặt tên và sao chép mã FC1 riêng.
3. Máy con: nhập cùng Web API Key, URL; dùng phần 2B và mã ghép nối (không dùng mật khẩu bố/mẹ).
4. Trước khi bấm Bắt đầu theo dõi, bố/mẹ cấp quyền hiện trên ứng dụng khác và thông báo. Tùy chọn **Bật khóa màn hình khi hết giờ** trên điện thoại: đọc yêu cầu, xác nhận Device Admin của Android; dùng PIN hệ thống sẵn có. TV không dùng khóa quản trị.
5. Bấm Bắt đầu theo dõi. Nếu lớp chặn xuất hiện ngay, dùng máy bố/mẹ cấp phiên. Chọn 1 phút để thử, sau đó thử các phiên dài hơn.
6. Máy bố/mẹ có thể bật **Bảo vệ bảng điều khiển** nếu đã thiết lập khóa màn hình Android. Khi app ra nền rồi mở lại sẽ cần xác thực.
7. Điều chỉnh thời gian, đồng ý hoặc từ chối yêu cầu, hạn chế ngay. Kiểm tra chỉ dấu quyền và thời gian phản hồi. Nếu thiết bị không trả lời, kiểm tra Internet, dịch vụ và thiết lập pin.
8. Khi không còn cần quản lý, chọn Dừng quản lý từ máy bố/mẹ, chờ thiết bị online xác nhận. Kiểm tra trực tiếp quyền quản trị đã bỏ và không còn lớp chặn; sau đó xóa bản ghi. Nếu lệnh chưa hoàn tất, không xóa bản ghi vội. Chủ thiết bị vẫn có thể bảo trì bằng Cài đặt Android (Device Admin/Apps/Force stop khi cần), không cần thay đổi hệ thống hoặc đặt lại mật khẩu.

TV: chỉ cài trên Android TV/Google TV có hỗ trợ sideload APK, dùng mã riêng. Xem cách cài theo tài liệu nhà sản xuất, kiểm thử remote/YouTube. Nếu TV không có quyền overlay, app không thể khóa toàn bộ TV.

## 6. Nâng cao: FCM thông báo đẩy (tùy chọn)

**Bước này có Cloud Functions và Cloud Scheduler (nếu chọn), cần tự quyết định về Firebase Blaze/billing. Không có dịch vụ server nào được triển khai hoặc bật thanh toán tự động bởi ChatGPT.** Dùng đồng bộ thường nếu không muốn thiết lập.

### Đăng ký ứng dụng Android
- Firebase Console > Project Settings > Your apps > Add app > Android, package name chính xác: vn.familycontrol.app.
- Có thể xem/tải google-services.json của ứng dụng đã đăng ký. Không cần đưa JSON vào kho mã, không cần build lại:
  - Android App ID = client_info.mobilesdk_app_id (ví dụ 1:...:android:...).
  - Project ID = project_info.project_id.
  - Project number = project_info.project_number (Sender ID).
  - Android API key = api_key.current_key của client tương ứng.
- Tất cả phải thuộc cùng dự án với REST Auth/Realtime Database. Không nhập mật khẩu hoặc key quản trị vào trường API key.
- Trên máy bố/mẹ, mở **Cấu hình nhận thông báo đẩy**, điền 4 thông tin và đăng ký. Kiểm tra app hiển thị “Đã đăng ký FCM”; điều này chỉ xác nhận lưu token, không xác nhận server đã triển khai. Cấp quyền thông báo.
- Máy con không cần FCM, chỉ gửi request/status qua REST.

### Triển khai server (cần tài khoản dự án, Node.js 22 và Firebase CLI)
Có thể dùng máy tính cài Node.js/Firebase CLI hoặc Google Cloud Shell, không cần Android Studio. Xem tài liệu Firebase chính thức trước khi bật Blaze.

1. Mở functions/config.js và thay cả databaseUrl bằng URL thực của RTDB và region đúng vùng RTDB, ví dụ asia-southeast1 nếu database ở Singapore; us-central1 nếu database ở đó. Không để YOUR-DATABASE. Không nhập khóa quản trị.
2. Mở terminal ở thư mục dự án có firebase.json.
3. Chạy:
   
       npm install -g firebase-tools
       firebase login
       npm install --prefix functions
       firebase deploy --only functions:notifyRequest,functions:notifyExpiry --project YOUR_PROJECT_ID

   Thay YOUR_PROJECT_ID bằng Project ID thật. Lệnh chỉ triển khai 2 function thông báo xin thêm/ hết giờ; cần tài khoản được phép quản trị. Kiểm tra phí/billing trước khi triển khai. Không chạy trên dự án dùng chung với công việc cơ quan.
4. Tuỳ chọn triển khai thông báo offline máy chủ:

       firebase deploy --only functions:notifyOffline --project YOUR_PROJECT_ID

   Hàm cứ 5 phút kiểm tra trạng thái gần nhất; scheduler và function có thể phát sinh phí. Đặt cảnh báo ngân sách, xem log và hạn mức. Nếu không triển khai hàm này, cảnh báo offline vẫn chạy khi dịch vụ trên máy bố/mẹ đồng bộ.
5. Thử con xin 15 phút trong khi app bố/mẹ ở nền. Phải nhận thông báo từ FCM và khi mở app xác nhận yêu cầu. Kiểm tra hết giờ khi cả hai có mạng, và offline nếu có scheduler. Không coi FCM đã chạy chỉ dựa vào token. Nếu không có Play services hoặc app bị force-stop, nhận thông báo có thể không hoạt động.
6. Tắt FCM trên máy bố/mẹ để hủy đăng ký. Để dừng chi phí server, xóa functions đã triển khai và kiểm tra Cloud Scheduler/billing trong console. Không xuất token, credentials hoặc log có token ra ngoài.

## 7. Kiểm thử trước khi giao thiết bị cho con

| Kiểm tra | Kết quả mong đợi |
|---|---|
| Cài và ghép 2 điện thoại | Bố/mẹ thấy máy con; chỉ cấp phép bằng tài khoản bố/mẹ |
| Cấp 1 phút | Nhận phiên, đếm ngược và mở lớp chặn |
| Hết giờ hoặc hạn chế ngay | Cảnh báo, overlay; nếu Device Admin + PIN bảo mật, khóa màn hình đúng một lần |
| Biết PIN mở màn hình | Overlay vẫn hạn chế nếu quyền còn, không khóa vòng lặp |
| Cuộc gọi khẩn cấp | Có thể dùng chức năng khẩn cấp hệ thống |
| Xin thêm → từ chối / đồng ý | Từ chối không mở; đồng ý tạo phiên mới |
| Mất mạng trong phiên | Phiên đã nhận vẫn hết hạn; không tự gia hạn |
| Ngừng gửi trạng thái trên 2 phút | Máy bố/mẹ đang online có cảnh báo mất phản hồi; không khẳng định nguyên nhân |
| Thu hồi overlay/admin/quyền thông báo | Nếu máy con còn đồng bộ, báo sự thay đổi lên máy bố/mẹ |
| Reboot | Kiểm tra dịch vụ tự phục hồi; nếu không, mở app. Chưa có phiên hợp lệ thì hạn chế |
| Bảo vệ bảng điều khiển | Sau khi rời app, trở lại phải xác thực bằng khóa Android |
| FCM với server đã triển khai | Thông báo xin phép/hết giờ về máy bố/mẹ ở nền, mở app để quyết định |
| Dừng quản lý | Máy con dừng, bỏ lớp chặn, hủy ghép; xác nhận quyền Device Admin đã bỏ |
| Rules kiểm tra bằng UID con | Không sửa grant/release, không đọc thiết bị khác hoặc pushTokens |
| TV | Kiểm tra overlay, thông báo và remote; không kỳ vọng khóa toàn bộ nếu hệ điều hành không cho phép |

## 8. Tài liệu kỹ thuật chính thức
- Android DevicePolicyManager: https://developer.android.com/reference/android/app/admin/DevicePolicyManager
- Android foreground services: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- Firebase Authentication REST: https://firebase.google.com/docs/reference/rest/auth
- FCM Android: https://firebase.google.com/docs/cloud-messaging/android/get-started
- Cloud Functions: https://firebase.google.com/docs/functions/get-started
- Realtime Database triggers: https://firebase.google.com/docs/functions/database-events
- Scheduled functions: https://firebase.google.com/docs/functions/schedule-functions
