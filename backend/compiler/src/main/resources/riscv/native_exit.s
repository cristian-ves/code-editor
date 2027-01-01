# Ends the program with the code in a0 (system call 93, exit).
.text
native_exit:
    mv s5, a0
    jal native_flush
    mv a0, s5
    li a7, 93
    ecall
