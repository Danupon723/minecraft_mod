# Minecraft mods

มอด Fabric สำหรับ Minecraft 1.21.1

| โฟลเดอร์ | มอด | เวอร์ชัน |
|---|---|---|
| `eclipseblade` | Eclipse Blade: ดาบ Eclipse และดาบธาตุดิน น้ำ ลม ไฟ | 1.1.0 |
| `eclipsearmor` | Eclipse Armor: ชุดเกราะ 5 ชุด พร้อมเลือดเพิ่มและสกิล | 1.0.0 |
| `elementalwings` | Elemental Wings: ปีกดิน น้ำ ลม ไฟ | 1.0.1 |
| `elementalbows` | Elemental Bows: ธนู Eclipse และธนูธาตุดิน น้ำ ลม ไฟ พร้อมสกิล | 1.0.0 |
| `eclipsetools` | Eclipse Tools: พลั่ว ที่ขุด ขวาน จอบ และค้อนขุด 3x3 | 1.0.0 |

## ดาวน์โหลดและติดตั้ง

ไฟล์ `.jar` ที่พร้อมใช้อยู่ใน [`release`](release) (`eclipse-mods-friends.zip` รวมทั้งห้ามอดไว้ในไฟล์เดียว)
ต้องมี Fabric Loader 0.16.0 ขึ้นไป, Fabric API 0.116.0 ขึ้นไป และ Java 21
อ่านวิธีติดตั้งและวิธีใช้ได้ใน [`release/วิธีติดตั้ง.txt`](release/วิธีติดตั้ง.txt)

## Build จากซอร์สโค้ด

ใช้ JDK 21 แล้วรันในโฟลเดอร์ของมอดที่ต้องการ

```
./gradlew build
```

ไฟล์ที่ได้อยู่ใน `build/libs`

## License

MIT ดูไฟล์ `LICENSE` ในโฟลเดอร์ของแต่ละมอด
