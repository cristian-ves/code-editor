package com.cunoc.contactoalien.api.mapper;

import com.cunoc.contactoalien.api.dto.AstNodeDto;
import com.cunoc.contactoalien.api.dto.CompileResponse;
import com.cunoc.contactoalien.api.dto.DiagnosticsResponse;
import com.cunoc.contactoalien.api.dto.ErrorDto;
import com.cunoc.contactoalien.api.dto.QuadrupleDto;
import com.cunoc.contactoalien.api.dto.SymbolDto;
import com.cunoc.contactoalien.api.dto.TypeDto;
import com.cunoc.contactoalien.compiler.ast.render.AstRenderer;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.pipeline.CompilationResult;
import com.cunoc.contactoalien.compiler.symbols.Symbol;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/** Turns the compiler's model into response DTOs. */
@Component
public class CompileResponseMapper {

    public CompileResponse toResponse(Language language, CompilationResult result) {
        List<ErrorDto> errors = result.errors().stream().map(this::toDto).toList();
        if (!result.analyzed()) {
            return new CompileResponse(language.displayName(), false, errors, null, null, null, null, List.of(), "", "",
                    "", "");
        }
        return new CompileResponse(
                language.displayName(),
                !result.hasErrors(),
                errors,
                toDto(AstRenderer.toView(result.ast())),
                AstRenderer.toDot(result.ast()),
                result.symbols().symbols().stream().map(this::toDto).toList(),
                result.types().rows().stream().map(this::toDto).toList(),
                toDtos(result.quadruples()),
                result.cCode(),
                result.cMessage(),
                result.riscvCode(),
                result.riscvMessage());
    }

    public DiagnosticsResponse toDiagnostics(CompilationResult result) {
        return new DiagnosticsResponse(result.errors().stream().map(this::toDto).toList());
    }

    private ErrorDto toDto(CompilerError error) {
        return new ErrorDto(error.phase().label(), error.message(), error.line(), error.column(), error.file());
    }

    private AstNodeDto toDto(AstRenderer.View view) {
        return new AstNodeDto(view.label(), view.children().stream().map(this::toDto).toList());
    }

    private SymbolDto toDto(Symbol symbol) {
        return new SymbolDto(symbol.name(), symbol.category().label(), symbol.type().name(), symbol.scope(),
                symbol.line(), symbol.column());
    }

    private List<QuadrupleDto> toDtos(List<Quadruple> quadruples) {
        return IntStream.range(0, quadruples.size()).mapToObj(i -> {
            Quadruple q = quadruples.get(i);
            return new QuadrupleDto(i + 1, q.op(), q.arg1(), q.arg2(), q.result());
        }).toList();
    }

    private TypeDto toDto(TypeTable.Row row) {
        return new TypeDto(row.name(), row.category(), row.detail());
    }
}
