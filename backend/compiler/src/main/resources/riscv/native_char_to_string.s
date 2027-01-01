.data
.align 2
char_text: .space 4
.text
native_char_to_string:
    mv t6, ra
    jal native_encode_char
    la t0, char_text
    sw a0, 0(t0)
    mv a0, t0
    jal native_new_string
    jr t6
