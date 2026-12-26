# Tạo APK FAMILY CONTROL online — không cần Android Studio

Bộ này chứa mã nguồn nâng cấp Family Control 0.2 và cấu hình GitHub Actions để biên dịch tự động trên máy chủ GitHub. Không có APK biên dịch sẵn trong ZIP; quy trình chưa chạy trên GitHub từ môi trường ChatGPT.

## 1. Tạo kho mã trên GitHub
- Tải và giải nén ZIP.
- Đăng nhập https://github.com/ hoặc tạo tài khoản cá nhân.
- Vào https://github.com/new, đặt tên FamilyControl, chọn **Private** và **Add a README file**, bấm Create repository. Không đăng mật khẩu hoặc khóa quản trị Firebase vào kho.
- Mở thư mục FamilyControl đã giải nén. Tại trang Code của kho vừa tạo chọn Add file > Upload files.
- Kéo **toàn bộ nội dung bên trong** thư mục FamilyControl (không kéo chính thư mục FamilyControl) lên trang GitHub, gồm thư mục app, tests, các tệp Gradle và thư mục ẩn .github. Bấm Commit changes.
- Xác nhận ở trang Code: settings.gradle, build.gradle, app/ và .github/workflows/build-apk.yml phải nằm ở thư mục gốc repo. Nếu phần .github chưa được tải, dùng Add file > Create new file, đặt tên .github/workflows/build-apk.yml, dán nội dung từ tệp tương ứng trong ZIP rồi Commit changes.

## 2. Tạo APK
- Mở tab Actions. Nếu GitHub yêu cầu bật Actions cho repo, xác nhận.
- Chọn workflow **Build Family Control APK** ở bên trái > Run workflow > Run workflow (nhánh mặc định).
- Chờ trạng thái xanh. Mở lần chạy vừa hoàn tất. Xem mục Artifacts.
- Bấm **FamilyControl-v0.2-APK**, tải ZIP xuống và giải nén. Trong đó sẽ có FamilyControl-v0.2-debug.apk và SHA256SUMS.txt. File APK đã được build và công cụ apksigner kiểm tra chữ ký debug nếu workflow chạy thành công.
- Nếu workflow đỏ, mở bước lỗi và gửi nội dung log không có thông tin bí mật cho ChatGPT để chỉnh mã nguồn. Workflow chỉ được cấu hình, chưa có lần chạy thành công được xác nhận.

## 3. Cài và thiết lập
- Chuyển FamilyControl-v0.2-debug.apk sang điện thoại; mở bằng trình quản lý tệp, cho phép cài ứng dụng từ nguồn đó nếu Android hỏi. Tắt quyền cài từ nguồn ngoài sau khi xong.
- Làm theo README_VI.md để tạo Firebase của gia đình, xác thực, publish database.rules.json và ghép nối thiết bị. Không cần Android Studio nữa.
- Thử với hai điện thoại trước, thời gian 1 phút. Cơ chế lớp chặn có thể không hiện trên TV tùy hãng và quyền Android.
- Các lần chạy GitHub tạo APK debug bằng khóa thử nghiệm; khóa có thể thay đổi giữa các lần build. Nếu cài bản mới bị báo chữ ký không khớp, cần gỡ bản cũ và ghép mới. Bản chính thức cần quy trình ký phát hành riêng với khóa do bạn kiểm soát.
- Không cần cài Gradle, Java hoặc Android Studio trên máy của bạn. GitHub Actions sử dụng hạn mức tài khoản; kiểm tra hạn mức/chi phí nếu có.

Tài liệu chính thức:
https://docs.github.com/en/repositories/working-with-files/managing-files/adding-a-file-to-a-repository
https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow
https://docs.github.com/en/actions/how-tos/manage-workflow-runs/download-workflow-artifacts
