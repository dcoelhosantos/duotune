package br.com.duotune.exception;

/** Exceção para violações de regra de negócio, validações de entrada, permissões ou ações inválidas do usuário. */
public class BusinessException extends RuntimeException {

    private final String code;
    private final ErrorType type;

    public BusinessException(String code, String message) {
        this(null, code, message);
    }

    public BusinessException(ErrorType type) {
        this(type, null, null);
    }

    public BusinessException(ErrorType type, String message) {
        this(type, null, message);
    }

    public BusinessException(ErrorType type, String code, String message) {
        super(message);
        this.type = type;
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public ErrorType getType() {
        return type;
    }
}