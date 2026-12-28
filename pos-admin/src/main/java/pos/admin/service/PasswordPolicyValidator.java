package pos.admin.service;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class PasswordPolicyValidator {

    private final int minLength;

    public PasswordPolicyValidator(@Value("${app.security.password.min-length:8}") int minLength) {
        this.minLength = Math.max(8, minLength);
    }

    public int getMinLength() {
        return minLength;
    }

    public Optional<String> validate(String password) {
        if (password == null || password.isEmpty()) {
            return Optional.of("Password wajib diisi.");
        }
        if (password.length() < minLength) {
            return Optional.of("Password minimal " + minLength + " karakter.");
        }
        boolean hasLower = false;
        boolean hasUpper = false;
        boolean hasDigit = false;
        boolean hasSymbol = false;
        for (int i = 0; i < password.length(); i++) {
            char ch = password.charAt(i);
            if (Character.isWhitespace(ch)) {
                return Optional.of("Password tidak boleh mengandung spasi.");
            }
            if (ch >= 'a' && ch <= 'z') {
                hasLower = true;
            } else if (ch >= 'A' && ch <= 'Z') {
                hasUpper = true;
            } else if (ch >= '0' && ch <= '9') {
                hasDigit = true;
            } else {
                hasSymbol = true;
            }
        }
        if (!hasLower || !hasUpper || !hasDigit || !hasSymbol) {
            return Optional.of("Password harus mengandung huruf kecil, huruf besar, angka, dan tanda baca/simbol.");
        }
        return Optional.empty();
    }
}
