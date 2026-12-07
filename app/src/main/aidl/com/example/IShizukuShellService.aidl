package com.example;

interface IShizukuShellService {
    void destroy() = 16777114;
    int getUid() = 1;
    String runAllowlistedCommand(int opCode, String arg1) = 2;
}
