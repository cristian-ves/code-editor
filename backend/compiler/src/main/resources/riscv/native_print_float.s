.text
native_print_float:
    mv a5, ra
    jal native_format_float
    jal native_print_text
    jr a5
