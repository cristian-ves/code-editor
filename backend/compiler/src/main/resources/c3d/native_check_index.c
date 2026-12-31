void native_check_index() {
    t1 = P + 1;
    t2 = stack[(int)t1];
    t1 = P + 2;
    t3 = stack[(int)t1];
    if (t2 < 0) goto L1;
    if (t2 < t3) goto L2;
L1:
    printf("\nError de ejecución: índice %d fuera de rango; ", (int)t2);
    printf("el arreglo tiene tamaño %d\n", (int)t3);
    exit(1);
L2:
    return;
}
