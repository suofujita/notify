package vn.nhacnho

/**
 * Khung chương trình 1734 - Kỹ thuật Điện tử - Viễn thông 2023 (ĐHBK Hà Nội), theo trang CTTBK → Chương trình đào tạo.
 * Chỉ có danh sách học phần chung, KHÔNG chứa kết quả của ai: môn đã qua và điểm nằm trong máy người dùng.
 * Mỗi dòng: mã HP | tên HP | kỳ học | số tín chỉ.
 */
val PROGRAM: List<ProgramGroup> = listOf(
    ProgramGroup(
        "LLCT", "Lý luận chính trị + Pháp luật đại cương", "Politics + General law", GroupKind.CORE, 13,
        """
        SSH1111|Triết học Mác - Lênin|1|3
        SSH1121|Kinh tế chính trị Mác - Lênin|2|2
        SSH1131|Chủ nghĩa xã hội khoa học|3|2
        SSH1141|Lịch sử Đảng cộng sản Việt Nam|4|2
        SSH1151|Tư tưởng Hồ Chí Minh|4|2
        EM1170|Pháp luật đại cương|2|2
        """,
    ),
    ProgramGroup(
        "TKHCB", "Toán và Khoa học cơ bản", "Mathematics and basic sciences", GroupKind.CORE, 32,
        """
        MI1111|Giải tích I|1|4
        MI1121|Giải tích II|2|3
        MI1131|Giải tích III|3|3
        MI1141|Đại số|1|4
        MI2020|Xác suất thống kê|3|3
        MI2010|Phương pháp tính|5|2
        PH1111|Vật lý đại cương I|1|2
        PH1122|Vật lý đại cương II|2|4
        PH3330|Vật lý điện tử|3|3
        IT1110|Tin học đại cương|2|4
        """,
    ),
    ProgramGroup(
        "CSCLN", "Cơ sở và cốt lõi ngành", "Basic and core of engineering", GroupKind.CORE, 49,
        """
        ET2100|Cấu trúc dữ liệu và giải thuật|4|2
        ET2000|Nhập môn kỹ thuật điện tử - viễn thông|1|2
        ET2021|Thực tập cơ bản|1|2
        ET2031|Kỹ thuật lập trình C/C++|4|2
        ET2040|Cấu kiện điện tử|4|3
        ET2050|Lý thuyết mạch|4|3
        ET2060|Tín hiệu và hệ thống|4|3
        ET3210|Trường điện từ|4|3
        ET2072|Lý thuyết thông tin|4|2
        ET3220|Điện tử số|5|3
        ET3230|Điện tử tương tự I|5|3
        ET3260|Kỹ thuật phần mềm ứng dụng|5|2
        ET3280|Anten và truyền sóng|5|2
        ET2080|Cơ sở kỹ thuật đo lường|5|2
        ET3250|Thông tin số|6|3
        ET3241|Điện tử tương tự II|6|2
        ET3300|Kỹ thuật vi xử lý|6|3
        ET3290|Đồ án thiết kế I|7|2
        ET4010|Đồ án thiết kế II|8|2
        ET4020|Xử lý tín hiệu số|5|3
        """,
    ),
    ProgramGroup(
        "KTBT", "Kiến thức bổ trợ", "Complementary knowledge", GroupKind.CORE, 9,
        """
        ET2022|Technical Writing and Presentation|6|3
        EM1010|Quản trị học đại cương|6|2
        EM1180|Văn hóa kinh doanh và tinh thần khởi nghiệp|7|2
        ED3280|Tâm lý học ứng dụng|6|2
        ED3220|Kỹ năng mềm|6|2
        ET3262|Tư duy công nghệ và thiết kế kỹ thuật|6|2
        CH2021|Đổi mới sáng tạo và khởi nghiệp||2
        ME3123|Thiết kế mỹ thuật công nghiệp||2
        ME3124|Thiết kế quảng bá sản phẩm||2
        """,
    ),
    ProgramGroup(
        "MOD1", "Mô đun 1: Kỹ thuật điện tử - Kỹ thuật máy tính", "Module 1: Electronics - Computer engineering", GroupKind.MODULE, 15,
        """
        ET4291|Hệ điều hành|7|3
        ET3310|Lý thuyết mật mã|7|3
        ET4250|Hệ thống viễn thông|7|3
        ET4230|Mạng máy tính|7|3
        ET4070|Cơ sở truyền số liệu|7|3
        """,
    ),
    ProgramGroup(
        "MOD2", "Mô đun 2: Kỹ thuật thông tin - Truyền thông", "Module 2: Information - Communications", GroupKind.MODULE, 15,
        """
        ET3310|Lý thuyết mật mã|7|3
        ET4250|Hệ thống viễn thông|7|3
        ET4230|Mạng máy tính|7|3
        ET4070|Cơ sở truyền số liệu|7|3
        ET3180|Thông tin vô tuyến|7|3
        """,
    ),
    ProgramGroup(
        "MOD3", "Mô đun 3: Kỹ thuật y sinh", "Module 3: Biomedical engineering", GroupKind.MODULE, 15,
        """
        ET4100|Cơ sở điện sinh học|7|2
        ET4471|Mạch xử lý tín hiệu y sinh|7|3
        ET4450|Giải phẫu và sinh lý học|7|2
        ET4110|Cảm biến và KT đo lường y sinh|7|3
        ET4480|Công nghệ chẩn đoán hình ảnh I|7|3
        ET4120|Thiết bị điện tử y sinh I|7|2
        """,
    ),
    ProgramGroup(
        "MOD4", "Mô đun 4: Kỹ thuật điện tử hàng không - Vũ trụ", "Module 4: Aerospace electronics", GroupKind.MODULE, 15,
        """
        ET3310|Lý thuyết mật mã|7|3
        ET4250|Hệ thống viễn thông|7|3
        ET3180|Thông tin vô tuyến|7|3
        ET4130|Truyền số liệu và chuyển tiếp điện văn|7|3
        ET4140|Định vị và dẫn đường điện tử||3
        """,
    ),
    ProgramGroup(
        "MOD5", "Mô đun 5: Kỹ thuật đa phương tiện", "Module 5: Multimedia", GroupKind.MODULE, 16,
        """
        ET3310|Lý thuyết mật mã|7|3
        ET4250|Hệ thống viễn thông|7|3
        ET4230|Mạng máy tính|7|3
        ET4070|Cơ sở truyền số liệu|7|3
        ET4260|Đa phương tiện||2
        ET4370|Kỹ thuật truyền hình||2
        """,
    ),
    ProgramGroup(
        "MOD6", "Mô đun 6: Thiết kế vi mạch", "Module 6: IC design", GroupKind.MODULE, 15,
        """
        ET4361|Hệ thống nhúng và thiết kế giao tiếp nhúng|7|3
        ET4358|Cơ sở công nghệ vi điện tử|7|3
        ET4340|Thiết kế VLSI|7|3
        ET4033|Thiết kế IC tương tự|7|3
        ET4356|Kiểm chứng và kiểm tra vi mạch|7|3
        """,
    ),
    ProgramGroup(
        "TT", "Thực tập kỹ thuật", "Engineering internship", GroupKind.CORE, 2,
        """
        ET3270|Thực tập kỹ thuật|8|2
        """,
    ),
    ProgramGroup(
        "DATN", "Đồ án tốt nghiệp", "Graduation thesis", GroupKind.CORE, 6,
        """
        ET4900|Đồ án tốt nghiệp cử nhân|8|6
        """,
    ),
    ProgramGroup(
        "NN", "Ngoại ngữ", "Foreign language", GroupKind.ZERO, 0,
        """
        FL1131|Tiếng Anh cơ sở 1|1|0
        FL1132|Tiếng Anh cơ sở 2|2|0
        FL1133|Tiếng Anh cơ sở 3|3|0
        FL1134|Tiếng Anh cơ sở 4|4|0
        FL1135|Tiếng Anh cơ sở 5|5|0
        """,
    ),
    ProgramGroup(
        "GDQP", "Giáo dục Quốc phòng - An ninh", "Military education", GroupKind.ZERO, 0,
        """
        MIL1210|Đường lối quốc phòng và an ninh của Đảng Cộng sản Việt Nam|1|0
        MIL1220|Công tác quốc phòng và an ninh|2|0
        MIL1230|Quân sự chung|2|0
        MIL1240|Kỹ thuật chiến đấu bộ binh và chiến thuật|2|0
        """,
    ),
    ProgramGroup(
        "GDTC", "Giáo dục thể chất", "Physical education", GroupKind.ZERO, 0,
        """
        PE1014|Lý luận TDTT|1|0
        PE1015|Thể dục tay không|1|0
        PE1024|Bơi lội|2|0
        PE2101|Bóng chuyền 1|3|0
        PE2102|Bóng chuyền 2|4|0
        PE2103|Bóng chuyền 3|5|0
        PE2201|Bóng đá 1|3|0
        PE2202|Bóng đá 2|4|0
        PE2203|Bóng đá 3|5|0
        PE2301|Bóng rổ 1|3|0
        PE2302|Bóng rổ 2|4|0
        PE2303|Bóng rổ 3|5|0
        PE2401|Bóng bàn 1|3|0
        PE2402|Bóng bàn 2|4|0
        PE2403|Bóng bàn 3|5|0
        PE2501|Cầu lông 1|3|0
        PE2502|Cầu lông 2|4|0
        PE2503|Cầu lông 3|5|0
        PE2601|Chạy|3,4,5|0
        PE2701|Nhảy cao|3,4,5|0
        PE2801|Nhảy xa|3,4,5|0
        PE2901|Xà kép, xà lệch|3,4,5|0
        PE2151|Erobic|3|0
        PE2251|Taekwondo 1|3|0
        PE2252|Taekwondo 2|4|0
        PE2253|Taekwondo 3|5|0
        PE2261|Karatedo|3|0
        PE3101|Chuyên sâu Bóng chuyền 1|1|0
        PE3102|Chuyên sâu Bóng chuyền 2|2|0
        PE3103|Chuyên sâu Bóng chuyền 3|3|0
        PE3104|Chuyên sâu Bóng chuyền 4|4|0
        PE3105|Chuyên sâu Bóng chuyền 5|5|0
        PE3201|Chuyên sâu Bóng đá 1|1|0
        PE3202|Chuyên sâu Bóng đá 2|2|0
        PE3203|Chuyên sâu Bóng đá 3|3|0
        PE3204|Chuyên sâu Bóng đá 4|4|0
        PE3205|Chuyên sâu Bóng đá 5|5|0
        PE3301|Chuyên sâu Bóng rổ 1|1|0
        PE3302|Chuyên sâu Bóng rổ 2|2|0
        PE3303|Chuyên sâu Bóng rổ 3|3|0
        PE3304|Chuyên sâu Bóng rổ 4|4|0
        PE3305|Chuyên sâu Bóng rổ 5|5|0
        PE1025|Pickleball|3|0
        """,
    ),
    ProgramGroup(
        "DANC", "Đồ án nghiên cứu", "Research project", GroupKind.EXTRA, 8,
        """
        ET4920|Đồ án nghiên cứu Cử nhân (KT Điện tử - Viễn thông)|8|8
        """,
    ),
)
