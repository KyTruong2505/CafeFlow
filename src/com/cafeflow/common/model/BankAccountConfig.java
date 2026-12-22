package com.cafeflow.common.model;

import java.io.Serializable;
import java.util.List;

/**
 * Tài khoản ngân hàng nhận chuyển khoản của quán — dùng sinh mã VietQR (chuẩn NAPAS 247) đúng số tiền hóa đơn.
 */
public class BankAccountConfig implements Serializable {
    private static final long serialVersionUID = 1L;

    /** Một số ngân hàng phổ biến cùng mã BIN NAPAS để chọn nhanh. */
    public record BankOption(String bin, String shortName, String fullName) implements Serializable {
        @Override
        public String toString() {
            return shortName + " — " + fullName;
        }
    }

    public static final List<BankOption> COMMON_BANKS = List.of(
            new BankOption("970436", "Vietcombank", "Ngân hàng TMCP Ngoại thương Việt Nam"),
            new BankOption("970418", "BIDV", "Ngân hàng TMCP Đầu tư và Phát triển Việt Nam"),
            new BankOption("970415", "VietinBank", "Ngân hàng TMCP Công thương Việt Nam"),
            new BankOption("970405", "Agribank", "Ngân hàng Nông nghiệp và Phát triển Nông thôn"),
            new BankOption("970407", "Techcombank", "Ngân hàng TMCP Kỹ thương Việt Nam"),
            new BankOption("970422", "MB Bank", "Ngân hàng TMCP Quân đội"),
            new BankOption("970416", "ACB", "Ngân hàng TMCP Á Châu"),
            new BankOption("970432", "VPBank", "Ngân hàng TMCP Việt Nam Thịnh Vượng"),
            new BankOption("970423", "TPBank", "Ngân hàng TMCP Tiên Phong"),
            new BankOption("970403", "Sacombank", "Ngân hàng TMCP Sài Gòn Thương Tín"));

    private final String bankBin;
    private final String bankShortName;
    private final String accountNumber;
    private final String accountName;
    private final boolean enabled;

    public BankAccountConfig(
            String bankBin,
            String bankShortName,
            String accountNumber,
            String accountName,
            boolean enabled) {
        this.bankBin = bankBin == null ? "" : bankBin.trim();
        this.bankShortName = bankShortName == null ? "" : bankShortName.trim();
        this.accountNumber = accountNumber == null ? "" : accountNumber.replaceAll("\\s+", "");
        this.accountName = accountName == null ? "" : accountName.trim();
        this.enabled = enabled;
    }

    public static BankAccountConfig defaultDemo() {
        return new BankAccountConfig("970436", "Vietcombank", "1234567890", "CAFEFLOW COFFEE", true);
    }

    public static String findBankName(String bin) {
        for (BankOption b : COMMON_BANKS) {
            if (b.bin().equals(bin)) {
                return b.shortName();
            }
        }
        return "Ngân hàng " + bin;
    }

    public String getBankBin() {
        return bankBin;
    }

    public String getBankShortName() {
        return bankShortName.isBlank() ? findBankName(bankBin) : bankShortName;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getAccountName() {
        return accountName;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** true khi đủ thông tin để sinh mã VietQR. */
    public boolean isUsable() {
        return enabled && bankBin.matches("\\d{6}") && accountNumber.matches("[0-9A-Za-z]{4,19}");
    }

    public BankAccountConfig deepCopy() {
        return new BankAccountConfig(bankBin, bankShortName, accountNumber, accountName, enabled);
    }
}
