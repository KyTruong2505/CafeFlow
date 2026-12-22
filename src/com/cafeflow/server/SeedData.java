package com.cafeflow.server;

import com.cafeflow.common.model.AuditLogEntry;
import com.cafeflow.common.model.BankAccountConfig;
import com.cafeflow.common.model.CafeDatabaseSnapshot;
import com.cafeflow.common.model.CafeTable;
import com.cafeflow.common.model.MenuCategory;
import com.cafeflow.common.model.MenuItem;
import com.cafeflow.common.model.MenuOption;
import com.cafeflow.common.model.MenuOptionGroup;
import com.cafeflow.common.model.Role;
import com.cafeflow.common.model.TableStatus;
import com.cafeflow.common.model.UserAccount;
import com.cafeflow.common.model.Voucher;
import com.cafeflow.common.util.PasswordUtil;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

public final class SeedData {
    private SeedData() {
    }

    public static String newQrToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    public static List<Voucher> defaultVouchers() {
        List<Voucher> list = new ArrayList<>();
        list.add(new Voucher("GIAM10", "Ưu đãi thành viên 10%",
                Voucher.DiscountType.PERCENT, 10, 30000L, 0L, true));
        list.add(new Voucher("GIAM20K", "Giảm 20K cho hóa đơn từ 100K",
                Voucher.DiscountType.FIXED, 20000L, 0L, 100000L, true));
        list.add(new Voucher("SINHVIEN", "Ưu đãi học sinh – sinh viên 15%",
                Voucher.DiscountType.PERCENT, 15, 25000L, 0L, true));
        list.add(new Voucher("HAPPYHOUR", "Happy Hour 14h–16h giảm 20%",
                Voucher.DiscountType.PERCENT, 20, 40000L, 50000L, false));
        return list;
    }

    public static CafeDatabaseSnapshot createInitialDatabase() {
        List<UserAccount> users = new ArrayList<>();
        users.add(new UserAccount("U-01", "admin", "Chủ quán / Admin",
                PasswordUtil.hashPassword("123456"), EnumSet.allOf(Role.class), true));
        users.add(new UserAccount("U-02", "quanly", "Quản lý Minh",
                PasswordUtil.hashPassword("123456"), EnumSet.of(Role.MANAGER), true));
        users.add(new UserAccount("U-03", "phucvu", "Phục vụ Lan",
                PasswordUtil.hashPassword("123456"), EnumSet.of(Role.WAITER), true));
        users.add(new UserAccount("U-04", "phache", "Pha chế Hùng",
                PasswordUtil.hashPassword("123456"), EnumSet.of(Role.BARISTA), true));
        users.add(new UserAccount("U-05", "thungan", "Thu ngân Thảo",
                PasswordUtil.hashPassword("123456"), EnumSet.of(Role.CASHIER), true));
        users.add(new UserAccount("U-06", "thungan2", "Thu ngân Huy",
                PasswordUtil.hashPassword("123456"), EnumSet.of(Role.CASHIER), true));

        List<CafeTable> tables = new ArrayList<>();
        String[] areas = {"Tầng trệt", "Tầng trệt", "Tầng trệt", "Tầng trệt",
                "Sân vườn", "Sân vườn", "Sân vườn", "Sân vườn",
                "Tầng lầu", "Tầng lầu", "Tầng lầu", "Tầng lầu"};
        int[] seats = {2, 2, 4, 4, 4, 4, 6, 6, 2, 4, 4, 6};
        for (int i = 1; i <= 12; i++) {
            String code = String.format("B%02d", i);
            String id = String.format("T%02d", i);
            String name = String.format("Bàn %02d", i);
            tables.add(new CafeTable(
                    id, code, name, areas[i - 1], seats[i - 1], TableStatus.AVAILABLE,
                    null, newQrToken(), false, null, 0L));
        }

        List<MenuCategory> categories = List.of(
                new MenuCategory("CAT-1", "Cà phê", 1),
                new MenuCategory("CAT-2", "Trà & Trà sữa", 2),
                new MenuCategory("CAT-3", "Đá xay", 3),
                new MenuCategory("CAT-4", "Bánh ngọt", 4));

        List<MenuOptionGroup> coffeeGroups = List.of(
                new MenuOptionGroup("OG-SIZE", "Size", false, true, List.of(
                        new MenuOption("OPT-S", "Size S", 0L),
                        new MenuOption("OPT-M", "Size M", 5000L),
                        new MenuOption("OPT-L", "Size L", 10000L))),
                new MenuOptionGroup("OG-TEMP", "Nhiệt độ", false, true, List.of(
                        new MenuOption("OPT-ICE", "Đá", 0L),
                        new MenuOption("OPT-LESS-ICE", "Ít đá", 0L),
                        new MenuOption("OPT-HOT", "Nóng", 0L))),
                new MenuOptionGroup("OG-SUGAR", "Mức đường", false, false, List.of(
                        new MenuOption("OPT-100", "100% đường", 0L),
                        new MenuOption("OPT-70", "70% đường", 0L),
                        new MenuOption("OPT-50", "50% đường", 0L),
                        new MenuOption("OPT-0", "Không đường", 0L))),
                new MenuOptionGroup("OG-CF-TOP", "Topping thêm", true, false, List.of(
                        new MenuOption("OPT-SHOT", "Thêm Espresso shot", 12000L),
                        new MenuOption("OPT-CREAM", "Kem sữa mặn", 8000L))));

        List<MenuOptionGroup> teaGroups = List.of(
                new MenuOptionGroup("OG-SIZE", "Size", false, true, List.of(
                        new MenuOption("OPT-S", "Size S", 0L),
                        new MenuOption("OPT-M", "Size M", 5000L),
                        new MenuOption("OPT-L", "Size L", 10000L))),
                new MenuOptionGroup("OG-SUGAR", "Mức đường", false, false, List.of(
                        new MenuOption("OPT-100", "100% đường", 0L),
                        new MenuOption("OPT-70", "70% đường", 0L),
                        new MenuOption("OPT-50", "50% đường", 0L),
                        new MenuOption("OPT-0", "Không đường", 0L))),
                new MenuOptionGroup("OG-TEA-TOP", "Topping thêm", true, false, List.of(
                        new MenuOption("OPT-PEARL", "Trân châu trắng", 7000L),
                        new MenuOption("OPT-CHEESE", "Kem cheese", 10000L),
                        new MenuOption("OPT-PEACH", "Thạch đào", 7000L))));

        List<MenuOptionGroup> blendedGroups = List.of(
                new MenuOptionGroup("OG-BL-SIZE", "Size", false, true, List.of(
                        new MenuOption("OPT-M", "Size M", 0L),
                        new MenuOption("OPT-L", "Size L", 8000L))),
                new MenuOptionGroup("OG-BL-TOP", "Topping thêm", true, false, List.of(
                        new MenuOption("OPT-WHIP", "Kem tươi whipping", 6000L),
                        new MenuOption("OPT-PEARL", "Trân châu trắng", 7000L))));

        List<MenuOptionGroup> cakeGroups = List.of(
                new MenuOptionGroup("OG-SERVE", "Cách dùng", false, false, List.of(
                        new MenuOption("OPT-WARM", "Hâm nóng", 0L),
                        new MenuOption("OPT-COLD", "Dùng lạnh", 0L))));

        List<MenuItem> menuItems = List.of(
                new MenuItem("M-01", "CAT-1", "Cà phê Sữa Đá", 29000L, "Cà phê phin đậm đà hòa quyện sữa đặc", true, coffeeGroups),
                new MenuItem("M-02", "CAT-1", "Cà phê Đen Đá", 25000L, "Cà phê Robusta rang mộc nguyên chất", true, coffeeGroups),
                new MenuItem("M-03", "CAT-1", "Bạc Xỉu", 32000L, "Nhiều sữa tươi béo mịn cùng cốt cà phê thơm", true, coffeeGroups),
                new MenuItem("M-04", "CAT-1", "Americano", 35000L, "Espresso pha loãng chuẩn vị thanh mát", true, coffeeGroups),
                new MenuItem("M-05", "CAT-1", "Latte Nóng / Đá", 45000L, "Espresso cùng sữa tươi đánh bọt mịn", true, coffeeGroups),
                new MenuItem("M-06", "CAT-2", "Trà Đào Cam Sả", 42000L, "Trà đen ủ lạnh cùng đào miếng và sả thơm", true, teaGroups),
                new MenuItem("M-07", "CAT-2", "Trà Vải Hoa Hồng", 42000L, "Hương hoa hồng dịu nhẹ kết hợp vải thiều", true, teaGroups),
                new MenuItem("M-08", "CAT-2", "Trà Sữa Ô Long", 39000L, "Ô long nướng đậm vị trà kết hợp sữa béo", true, teaGroups),
                new MenuItem("M-09", "CAT-2", "Hồng Trà Macchiato", 45000L, "Hồng trà thanh mát phủ lớp kem cheese mặn", true, teaGroups),
                new MenuItem("M-10", "CAT-3", "Matcha Đá Xay", 52000L, "Bột matcha Nhật Bản xay mịn cùng sữa tươi", true, blendedGroups),
                new MenuItem("M-11", "CAT-3", "Chocolate Đá Xay", 49000L, "Sô cô la đắng ngọt vừa kết hợp đá xay", true, blendedGroups),
                new MenuItem("M-12", "CAT-4", "Croissant Bơ Pháp", 35000L, "Bánh sừng trâu nhiều lớp giòn rụm", true, cakeGroups),
                new MenuItem("M-13", "CAT-4", "Tiramisu Cacao", 45000L, "Bánh lạnh hương cà phê và phô mai mascarpone", true, cakeGroups));

        List<AuditLogEntry> logs = List.of(
                new AuditLogEntry("AUD-0001", System.currentTimeMillis(), "SYSTEM", "Hệ thống",
                        "INIT_SEED", "CAFEFLOW", "Khởi tạo dữ liệu mẫu quán CaféFlow"));

        return new CafeDatabaseSnapshot(
                1L,
                100L,
                users,
                tables,
                new ArrayList<>(),
                new ArrayList<>(categories),
                new ArrayList<>(menuItems),
                new ArrayList<>(),
                new ArrayList<>(),
                new LinkedHashMap<>(),
                new ArrayList<>(logs))
                .withPaymentSettings(defaultVouchers(), BankAccountConfig.defaultDemo());
    }
}
