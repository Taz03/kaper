# Kaper

Kaper is a realtime multiplayer PvP game built using Kotlin Multiplatform. Your aim is to capture more area and eliminate other players. (Inspired by Paper.io and Slither.io)

### Screenshots:
<img width="569" height="468" alt="image" src="https://github.com/user-attachments/assets/2efd4417-adc2-4eb4-bf2f-9bc475909527" />

| **Desktop game** | **Mobile game** |
|:---:|:---:|
| <img width="1762" height="1180" alt="image" src="https://github.com/user-attachments/assets/ffc99872-bd75-47e3-992b-a0b57b6c8ba5" /> | <img width="756" height="1600" alt="image" src="https://github.com/user-attachments/assets/34c4b0a9-f4ae-4f62-84f9-051c0a87ce2b" /> |

### Features:
- Realtime multiplayer PvP
- Cross platform
- Two controls: Cursor and Joystick
- Lightweight ktor websocket server using Protobuf for communication
- 100% Kotlin — KMP/CMP
- Fully Open source, both frontend and the backend

### Video Demo
[5 mintue screencast to demo the functionality](https://drive.google.com/file/d/12u0V_POwSMhfOQDC9m7wP_-h85IaNFg7/view?usp=sharing)

## Technical Details
**KMP Targets: Android, iOS, Desktop, Web, Server**

The ktor backend holds all the players info and game state, and it runs the game loop at 30 Ticks Per Second.

The ktor client connects to the server using websocket at the provided address. Upon connection the client and server exchanges initial data like username, color and uuid.

All the exchanges happen using common serialized types stored in `core` module serialized using kotlinx-serialization using the **Protobuf** format, which is faster and smaller than something like JSON.

The client then draws the recieved information on a Compose Canvas which is fully KMP compatible and runs on all platforms. So theres no platform specific code.

The client also uses expect actual logic to use the most appropriate control type based on the platform.

## How to run
### Server
Make a fat jar of the ktor server by running the gradle command
```bash
./gradlew buildFatJar
```
This would create a fat jar at the location `./server/build/libs/server-all.jar`.
<br>
Send this jar to your server using scp or run it directly
```bash
java -jar server-all.jar
```
This would run the server at the local ip at port 8080.
<br>

If its on a local machine you can use cloudflare tunnel to take traffic from outside and invite your friends to play with you.
```bash
cloudflared tunnel --url http://localhost:8080
```
This would open a temporary cloudflare tunnel and give you an url in the output which you can share with your friends to play together.

### Client
##### Web
Export the website using the gradle command, and host it using any static host.
```bash
./gradlew wasmJsBrowserDistribution
```

##### Android / iOS
Connect the device to your PC and run it using Android Studio to get it on device.

##### Desktop
Run the desktop target using Android Studio.

### Start the Game
Enter your name and choose a color.

Enter the server address if local hosted then it'll be `ws://<private ip>:8080` or if using cloudflare tunnel enter the url given by cloudflare tunnel replacing `https` with `wss`.
<br>
Press "Test Ping" to test your network latency and make sure it is connecting to the server properly.

Press play.
