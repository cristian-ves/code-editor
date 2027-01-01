# UTF-8 of the character in a0: its bytes, the first one in the lowest position, in a0 and how many they are in a1.
.text
native_encode_char:
    mv t0, a0
    li a1, 1
    li t1, 128
    bltu t0, t1, native_encode_char_3
    andi a0, t0, 63
    ori a0, a0, 128
    srli t0, t0, 6
    li a1, 2
    li t1, 32
    li t2, 192
    bltu t0, t1, native_encode_char_2
native_encode_char_1:
    andi t3, t0, 63
    ori t3, t3, 128
    slli a0, a0, 8
    or a0, a0, t3
    srli t0, t0, 6
    addi a1, a1, 1
    srli t1, t1, 1
    srli t2, t2, 1
    ori t2, t2, 128
    bgeu t0, t1, native_encode_char_1
native_encode_char_2:
    or t0, t0, t2
    slli a0, a0, 8
    or a0, a0, t0
native_encode_char_3:
    ret
