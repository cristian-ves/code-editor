.text
native_float_to_string:
    mv a5, ra
    jal native_format_float
    jal native_new_string
    jr a5
