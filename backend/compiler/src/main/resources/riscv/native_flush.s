# Writes what waits in out_buffer (system call 64, write).
.text
native_flush:
    la t0, out_count
    lw a2, 0(t0)
    sw zero, 0(t0)
    li a0, 1
    la a1, out_buffer
    li a7, 64
    ecall
    ret
