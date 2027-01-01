# Prints the message at a0, which ends in 0, and stops the program with code 1.
.text
native_fail:
    mv s5, a0
native_fail_1:
    lbu a0, 0(s5)
    beqz a0, native_fail_2
    jal native_put
    addi s5, s5, 1
    j native_fail_1
native_fail_2:
    li a0, 1
    j native_exit
