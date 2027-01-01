.text
native_print_int:
    mv t6, ra
    jal native_format_int
    jal native_print_text
    jr t6
