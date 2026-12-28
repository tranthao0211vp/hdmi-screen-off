package com.example.hdmiscreenoff;

interface IScreenControlService {
    void destroy() = 16777114;
    boolean setInternalDisplayPower(boolean turnOn) = 1;
    boolean setDisplayConfig(int width, int height, int density) = 2;
    boolean resetDisplayConfig() = 3;
}
