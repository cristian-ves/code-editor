# Prints the string at a0: a word with its length and then its bytes. A null string prints "null".
.data
text_null: .ascii "null"
.text
native_print_string:
    beqz a0, native_print_string_1
    lw a1, 0(a0)
    addi a0, a0, 4
    j native_print_text
native_print_string_1:
    la a0, text_null
    li a1, 4
    j native_print_text
