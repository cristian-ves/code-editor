package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.TokenDto;
import com.cunoc.contactoalien.api.dto.TokenizeRequest;
import com.cunoc.contactoalien.api.dto.TokenizeResponse;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.syntax.TokenClassifier;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Colors source code for the editor. Only the lexer runs, so nothing else of the compiler is involved. */
@Service
public class TokenizeService {

    public TokenizeResponse tokenize(TokenizeRequest request) {
        if (request == null || request.content() == null) {
            throw new InvalidRequestException("La petición debe incluir 'content' y 'language' o 'path'.");
        }
        Language language = languageOf(request).orElseThrow(() -> new InvalidRequestException(
                "No se reconoce el lenguaje. Use 'language' (y, z o pig) o un 'path' con extensión .y, .z o .pig."));
        return new TokenizeResponse(TokenClassifier.classify(request.content(), language).stream()
                .map(t -> new TokenDto(t.line(), t.column(), t.length(), t.category().id()))
                .toList());
    }

    private static Optional<Language> languageOf(TokenizeRequest request) {
        if (request.language() != null && !request.language().isBlank()) {
            String id = request.language().strip().toLowerCase(Locale.ROOT);
            for (Language language : Language.values()) {
                if (language.extension().equals(id) || language.name().toLowerCase(Locale.ROOT).equals(id)) {
                    return Optional.of(language);
                }
            }
            return Optional.empty();
        }
        return request.path() == null ? Optional.empty() : Language.fromFileName(request.path().strip());
    }
}
