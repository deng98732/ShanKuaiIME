# Architecture

```mermaid
flowchart TD
    IME["ShanKuaiInputMethodService"] --> CTRL["KeyboardController"]
    CTRL --> REND["KeyboardViewRenderer"]
    CTRL --> CORE["com.shankuai.ime.core"]
    UI["MainActivity"] --> UPD["com.shankuai.ime.updater"]
    UPD --> CORE
```
