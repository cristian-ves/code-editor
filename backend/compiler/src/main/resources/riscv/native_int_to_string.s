.text
native_int_to_string:
    mv t6, ra
    jal native_format_int
    jal native_new_string
    jr t6
