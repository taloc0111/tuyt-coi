# Tuýt Còi: hướng dẫn sử dụng

*[English README](README.md)*

Tuýt Còi giúp bố mẹ giới hạn giờ xem tivi của con trên **Android TV và Google TV**. Hết giờ, gà trống trọng tài thổi còi và khóa màn hình. Muốn xem thêm thì phải có mã của bố mẹ.

| Còn giờ | Hết giờ |
| --- | --- |
| ![Màn hình chính của Tuýt Còi với gà trống trọng tài](docs/images/dashboard.jpg) | ![Màn hình khóa khi con đã hết giờ xem](docs/images/lock.jpg) |

**Mục lục:** [Cài lên tivi](#1-cài-lên-tivi) · [Thiết lập lần đầu](#2-thiết-lập-lần-đầu) · [Thêm các bé](#3-thêm-các-bé) · [Chọn ứng dụng](#4-chọn-ứng-dụng) · [Đặt giờ xem](#5-đặt-giờ-xem) · [Dùng hằng ngày](#6-dùng-hằng-ngày) · [Dùng điện thoại](#7-dùng-điện-thoại-của-bố-mẹ) · [Khi đã ẩn biểu tượng](#8-mở-lại-khi-đã-ẩn-biểu-tượng) · [Cập nhật và gỡ](#9-cập-nhật-và-gỡ) · [Xử lý sự cố](#10-xử-lý-sự-cố) · [Điều cần biết](#11-điều-cần-biết)

## 1. Cài lên tivi

Có ba cách, cách đầu dễ nhất vì không cần USB hay máy tính.

### Dùng Downloader (nên chọn)

1. Trên tivi, vào Google Play cài **Downloader** (của AFTVnews).
2. Mở Downloader, chọn ô nhập địa chỉ, gõ mã **9572953** rồi chọn **Go**. Trang chờ hiện khoảng 6 giây rồi tự tải, không cần bấm gì.
3. Tải xong, tivi hỏi có cài không. Lần đầu tivi sẽ chặn: chọn **Cài đặt**, cho phép Downloader cài ứng dụng, rồi nhấn **Back** để quay lại.
4. Chọn **Cài đặt**, rồi **Mở**.
5. Cài xong, xóa tệp vừa tải trong Downloader và tắt lại quyền ở bước 3.

### Dùng USB

1. Tải `Tuyt-Coi.apk` ở [trang phát hành](../../releases/latest) về máy tính. Chép tệp vào USB (nên định dạng FAT32) rồi cắm vào tivi.
2. Trên tivi, vào Google Play cài **X-plore File Manager**.
3. Mở X-plore, chọn ổ USB, chọn tệp APK rồi nhấn **OK**.
4. Nếu tivi chặn, vào **Cài đặt → Ứng dụng → Quyền truy cập đặc biệt → Cài ứng dụng không rõ nguồn gốc**, bật cho X-plore rồi mở lại tệp.
5. Chọn **Cài đặt**, rồi **Mở**. Cài xong nhớ tắt lại quyền ở bước 4.

### Gửi từ điện thoại qua Wi-Fi

1. Tải `Tuyt-Coi.apk` ở [trang phát hành](../../releases/latest) về điện thoại. Trên iPhone, lưu vào ứng dụng **Tệp**.
2. Cài **LocalSend** trên điện thoại và tivi. Cài thêm **X-plore File Manager** trên tivi.
3. Cho hai máy vào cùng Wi-Fi. Mở LocalSend trên tivi, để ở màn **Nhận**.
4. Trên điện thoại, chọn **Gửi → Tệp**, chọn tệp APK rồi chọn tên tivi.
5. Trên tivi, chấp nhận tệp. Mở X-plore → **Internal shared storage → Download**, chọn tệp APK để cài.

## 2. Thiết lập lần đầu

Mở **Tuýt Còi** trong danh sách ứng dụng. Muốn dùng tiếng Anh thì đổi ở dòng **Ngôn ngữ / Language**.

1. **Cấp quyền.** Chọn từng dòng, nhấn **OK**, bật cho Tuýt Còi rồi nhấn **Back** để quay lại.

   | Quyền | Để làm gì |
   | --- | --- |
   | Hiện trên ứng dụng khác | Bắt buộc. Hiện đồng hồ đếm ngược và màn hình khóa. |
   | Truy cập dữ liệu sử dụng | Bắt buộc. Biết ứng dụng nào đang mở. |
   | Cho phép thông báo | Có trên Android 13 trở lên. |
   | Quản trị viên thiết bị | Nên bật nếu có. Giúp khóa màn hình khi hết giờ và khó gỡ ứng dụng hơn. |

2. **Đặt mã bố mẹ.** Chọn **Hoàn tất**, nhập 6 số hai lần. Ghi mã ở nơi con không thấy.
3. **Ẩn biểu tượng.** Chọn **Ẩn (nên chọn)**. Nếu để biểu tượng, con có thể nhấn giữ rồi gỡ ứng dụng.

Màn hình chính ghi **Đang hoạt động** là xong.

## 3. Thêm các bé

Chỉ có một bé, hoặc cả nhà dùng chung số phút, thì bỏ qua bước này.

1. Vào **Cài đặt (Bố mẹ)**, nhập mã, chọn **Các bé → Thêm bé**.
2. Nhập tên, chọn **Tiếp tục**, rồi đặt mã 4 số cho bé. Mã các bé phải khác nhau.
3. Chỉnh số phút từng bé bằng phím **◀ ▶**. Mặc định 45 phút ngày thường, 1 giờ cuối tuần và ngày lễ.

4. Có từ hai bé trở lên thì đặt cách tính giờ khi xem cùng nhau ở hai dòng **Xem chung** đầu trang:
   - **Trừ giờ từng bé** (mặc định): mọi bé trong nhóm đều bị trừ giờ.
   - Chọn số phút, ví dụ 30 phút: cả nhà có thêm 30 phút xem chung mỗi ngày, không trừ giờ riêng của bé nào.

Thêm được tối đa 5 bé.

![Màn hình hỏi ai đang xem, kèm số phút còn lại của từng bé](docs/images/chooser.jpg)

## 4. Chọn ứng dụng

Vào **Cài đặt (Bố mẹ) → Ứng dụng**. Dùng **◀ ▶** chọn một trong ba mức:

| Mức | Khi con mở ứng dụng |
| --- | --- |
| **Không giới hạn** | Dùng bình thường, không trừ giờ. |
| **Tính giờ** | Trừ vào giờ xem của con. Hết giờ thì khóa. |
| **Chặn** | Phải nhập mã bố mẹ mới mở được, không trừ giờ. |

![Danh sách ứng dụng với ba mức Không giới hạn, Tính giờ và Chặn](docs/images/apps.jpg)

Cài sẵn như sau:

- **YouTube, YouTube Kids, YouTube Music:** Tính giờ.
- **Google Play:** Chặn, để con không tự cài hay gỡ ứng dụng.
- **Ứng dụng mới cài:** Tính giờ. Đổi được ở dòng đầu danh sách.
- **Ứng dụng khác đã có trên tivi:** Không giới hạn. Hãy chuyển Netflix, trình duyệt và các ứng dụng xem phim sang **Tính giờ**, nếu không con sẽ sang đó xem tiếp.
- **Downloader:** nếu đã dùng để cài Tuýt Còi thì chuyển sang **Chặn**, vì nó có sẵn trình duyệt web.

Các ứng dụng **Tính giờ** dùng chung số phút. Ví dụ con có 45 phút, xem YouTube 30 phút thì còn 15 phút cho ứng dụng khác.

### Không cho con cài thêm ứng dụng

Tuýt Còi chặn những chỗ có thể cài ứng dụng. Trong **Cài đặt (Bố mẹ) → Ứng dụng**:

1. Để **Google Play Store** ở mức **Chặn**. Mức này đã chọn sẵn.
2. Chuyển **Downloader**, **X-plore**, **LocalSend** và trình duyệt sang **Chặn**, nếu tivi có. Con có thể dùng chúng để cài ứng dụng từ ngoài.
3. Chuyển **Ứng dụng mới cài** sang **Chặn**. Ứng dụng nào lọt vào, ví dụ cài từ điện thoại qua Google Play, con cũng phải có mã mới mở được.

Khi bố mẹ muốn cài, mở Google Play và nhập mã. Cài xong nhấn **Home** là khóa lại. Muốn con dùng ứng dụng vừa cài thì chuyển nó sang **Tính giờ**.

## 5. Đặt giờ xem

Vào **Cài đặt (Bố mẹ) → Thời gian**. Mọi thay đổi tự lưu.

- **Số phút mỗi ngày:** từ 15 phút đến 6 giờ, riêng cho từng ngày trong tuần. Chưa thêm bé nào thì mặc định 90 phút. Đã thêm bé thì số phút nằm ở mục **Các bé**.
- **Giờ cấm xem:** bật **Giờ đi ngủ**, **Nghỉ trưa** hoặc **Giờ học tối**, rồi đặt giờ bắt đầu và kết thúc.
- **Nghỉ mắt:** chọn **Nghỉ mắt sau mỗi** 15, 30, 45 phút hoặc 1 giờ, và **Thời gian nghỉ mắt** 1, 3, 5 hoặc 10 phút.
- **Nhắc trước:** báo cho con khi còn 3, 5 hoặc 10 phút.
- **Chế độ Ngày lễ:** chọn **Chỉ hôm nay** hoặc **Bật dài ngày** để dùng số phút ngày lễ.

## 6. Dùng hằng ngày

**Con xem**

1. Con mở YouTube. Nếu đã thêm các bé, tivi hỏi **Ai đang xem?**, con chọn tên và nhập mã của mình.
2. Góc màn hình đếm ngược số phút còn lại. Về màn hình chính hoặc tắt màn hình thì ngừng đếm, giờ còn lại vẫn giữ.
3. Hết giờ, màn hình khóa hiện ra. Nếu có nhiều bé, chỉ bé đó bị khóa. Chọn **Đổi người xem** để bé khác xem tiếp.
4. Qua 0 giờ, theo giờ trên tivi, con có lại số phút mới.

Khi các bé xem cùng nhau, chọn **Xem chung**, bỏ chọn bé nào không xem rồi nhấn **Tiếp tục**. Sau đó làm một trong hai cách:

- Bố mẹ nhập mã một lần cho cả nhóm, trên tivi hoặc trên điện thoại.
- Từng bé nhập mã của mình, bé nào trước cũng được.

Bình thường, giờ trừ cho từng bé trong nhóm và bé nào hết giờ trước thì cả nhóm dừng. Muốn xem chung có số phút riêng thì đặt trong mục **Các bé**.

**Bố mẹ cho xem thêm**

Trên màn hình khóa, chọn **Mở khóa (Bố mẹ)**, nhập mã rồi chọn **+15**, **+30**, **+60 phút** hoặc **Cho xem tự do hôm nay**.

**Bố mẹ muốn xem**

Ở màn **Ai đang xem?**, chọn **Bố mẹ**, nhập mã rồi chọn **Bố mẹ xem · Không tính giờ**.

**Khóa ngay hoặc tính lại từ đầu**

- **Hệ thống → Thao tác nhanh · Tạm khóa hôm nay** khóa mọi ứng dụng **Tính giờ** đến hết ngày.
- **Hệ thống → Đặt lại giờ xem hôm nay** đưa số phút đã xem về 0. Có nhiều bé thì chọn **Các bé → Đặt lại hôm nay** của từng bé.

## 7. Dùng điện thoại của bố mẹ

Nhập mã trên tivi thì con ngồi cạnh nhìn thấy. Hai cách dưới đây tránh việc đó, đều nằm trong **Cài đặt (Bố mẹ) → Bảo mật**. Nên bật cả hai, lúc con không ngồi cạnh.

### Mã đổi liên tục

1. Chọn **Mã đổi liên tục trên điện thoại**. Tivi hiện mã QR.
2. Quét bằng Google Authenticator, hoặc bằng Camera của iPhone (iOS 18 trở lên) rồi lưu vào ứng dụng **Mật khẩu**. Điện thoại của người còn lại cũng quét mã này.
3. Chọn **Tiếp tục**, nhập mã đang hiện trên điện thoại để kiểm tra.

Mã đổi mỗi 30 giây và chỉ dùng được một lần, nên con có thấy cũng không dùng lại được. Không cần mạng, nhưng tivi và điện thoại phải đúng giờ. Mã 6 số cố định vẫn dùng được khi không có điện thoại.

### Điều khiển từ điện thoại

1. Chọn **Điều khiển từ điện thoại**. Tivi hiện mã QR.
2. Cho điện thoại vào cùng Wi-Fi với tivi, quét mã QR bằng Camera rồi nhập mã bố mẹ.
3. Trong Safari, chọn **Chia sẻ → Thêm vào MH chính** để lần sau mở nhanh.

![Trang điều khiển trên điện thoại với số phút còn lại của từng bé](docs/images/phone.jpg)

Trên trang này, bố mẹ cho từng bé thêm giờ, hoặc nhập mã rồi bấm **Mở trên tivi** khi tivi đang chờ mã.

Trang chỉ chạy trong Wi-Fi ở nhà và không mã hóa. Hãy đặt mật khẩu cho Wi-Fi, và nhập **mã đổi liên tục** thay cho mã cố định.

## 8. Mở lại khi đã ẩn biểu tượng

1. Mở **Cài đặt** của tivi (hình bánh răng) và đợi khoảng một giây.
2. Nhập mã bố mẹ.
3. Chọn **Vào Cài đặt Tuýt Còi**.

Muốn hiện lại biểu tượng, vào **Bảo mật** và tắt **Ẩn biểu tượng ở Home**.

## 9. Cập nhật và gỡ

- **Cập nhật:** làm lại các bước ở [mục 1](#1-cài-lên-tivi) để cài đè bản mới. Mã **9572953** luôn tải bản mới nhất. Mã bố mẹ, hồ sơ các bé và số phút đã xem được giữ nguyên.
- **Gỡ:** vào **Cài đặt (Bố mẹ) → Hệ thống → Gỡ ứng dụng an toàn**. Mọi thiết lập sẽ mất.

## 10. Xử lý sự cố

| Hiện tượng | Cách xử lý |
| --- | --- |
| Tivi không mở trang cấp quyền | Vào **Cài đặt tivi → Ứng dụng → Quyền truy cập đặc biệt** để bật hai quyền bắt buộc. Tivi ẩn luôn mục này thì xem phần ADB bên dưới. |
| Không đếm giờ | Kiểm tra ứng dụng đã để **Tính giờ** chưa, và hai quyền bắt buộc trong **Hệ thống → Quyền hệ thống**. |
| Rút điện, cắm lại thì không khóa nữa | Một số tivi thu hồi quyền khi khởi động lại. Mở lại Tuýt Còi, kiểm tra hai quyền và cho phép chạy nền nếu tivi có mục này. |
| Mở Cài đặt tivi mà không hỏi mã | Kiểm tra **Bảo mật → Khóa Cài đặt TV và gỡ ứng dụng**. Một số hãng dùng trang cài đặt riêng mà Tuýt Còi chưa nhận ra. |
| Mã trên điện thoại luôn sai | Kiểm tra giờ trên tivi. Tạm dùng mã 6 số cố định. |
| Điện thoại không mở được trang | Kiểm tra cùng Wi-Fi và tắt VPN. Tivi có thể đã đổi địa chỉ, hãy quét lại mã QR. |
| Hết giờ nhưng tivi không tắt | Chỉ tivi có quyền **Quản trị viên thiết bị** mới khóa được màn hình. Tivi khác sẽ về màn hình chính. |

<details>
<summary><b>Quên mã, hoặc tivi ẩn mục cấp quyền (cần máy tính có ADB)</b></summary>

Cài [Android SDK Platform Tools](https://developer.android.com/tools/releases/platform-tools) trên máy tính. Trên tivi, bật **Tùy chọn nhà phát triển** (nhấn **OK** 7 lần ở **Số bản dựng**), bật gỡ lỗi rồi kết nối với máy tính.

Cấp quyền từ máy tính:

```text
adb shell appops set com.tuytcoi.tv SYSTEM_ALERT_WINDOW allow
adb shell appops set com.tuytcoi.tv GET_USAGE_STATS allow
```

Quên mã thì tạm dừng Tuýt Còi bằng lệnh sau, rồi vào Cài đặt tivi xóa dữ liệu của Tuýt Còi và thiết lập lại:

```text
adb shell appops set com.tuytcoi.tv GET_USAGE_STATS ignore
```

Cài đặt tivi đang bị khóa bằng mã, nên cách này chỉ dùng được nếu tivi đã cho phép máy tính gỡ lỗi **từ trước**. Xong việc, nhớ tắt gỡ lỗi nếu con biết dùng máy tính.

</details>

## 11. Điều cần biết

- **Tuýt Còi không biết ai đang ngồi xem.** Bé này nhập mã rồi đưa bé khác xem thì vẫn trừ giờ của bé nhập mã.
- **Không lọc nội dung.** Tuýt Còi không phân biệt được video ngắn, video thường hay nội dung không hợp tuổi. Hãy dùng thêm YouTube Kids hoặc tài khoản có phụ huynh giám sát.
- **Đầu thu, máy chơi game cắm qua HDMI và truyền hình** thường không tính giờ được, trừ khi chúng có tên trong mục **Ứng dụng**.
- **Lúc tivi vừa bật** có một khoảng ngắn chưa khóa.
- **Mới thử trên giả lập Android TV 14 và một tivi Xiaomi.** Tivi hãng khác có thể khác một chút, nên cài xong hãy thử hết các bước ở mục 6.
- **Bấm OK thật nhanh ở hộp gỡ ứng dụng** có thể gỡ xong trước khi màn nhập mã kịp hiện. Vì vậy nên ẩn biểu tượng và chặn Google Play.

**Quyền riêng tư:** mọi dữ liệu nằm trên tivi, không gửi ra Internet. Tuýt Còi không xem hay lưu tên video con xem.

---

Tác giả: **Tạ Lộc**. Có sử dụng mã nguồn của Lê Kim Phi, theo [giấy phép MIT](LICENSE). Dự án độc lập, không liên kết với Google hay YouTube.
