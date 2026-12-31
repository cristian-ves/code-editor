void native_print_string() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    if (t2 != 0) goto L1;
    printf("null");
    return;
L1:
    t3 = heap[(int)t2];
    if (t3 == -1) goto L2;
    printf("%c", (int)t3);
    t2 = t2 + 1;
    goto L1;
L2:
    return;
}
