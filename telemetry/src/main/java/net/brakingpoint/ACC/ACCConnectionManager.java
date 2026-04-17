package net.brakingpoint.ACC;

import java.net.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.atomic.AtomicBoolean;

public class ACCConnectionManager {
    private  String IP_ADDR = "127.0.0.1";
    private  int PORT = 9000;
    private final AtomicBoolean isConnected = new AtomicBoolean(false);
    private DatagramSocket socket;

    public void startConnectionLoop(String sAddress) {
        IP_ADDR = sAddress;
        new Thread(() -> {
            try {
                socket = new DatagramSocket();
                InetAddress address = InetAddress.getByName(IP_ADDR);
                
                // Keep trying until we receive our first telemetry packet
                while (!isConnected.get()) {
                    sendHandshake(address);
                    System.out.println("Handshake sent... waiting for game.");
                    
                    // Wait 2 seconds between attempts to avoid flooding
                    Thread.sleep(2000); 
                }
                
                System.out.println("Connection established! Handshake watchdog stopping.");
                
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void sendHandshake(InetAddress address) throws Exception {
        // ACC Registration Packet (ID 1, Version 4)
        ByteBuffer buffer = ByteBuffer.allocate(12);
        buffer.order(ByteOrder.LITTLE_ENDIAN);
        
        buffer.put((byte) 1);     // Packet ID: Register
        buffer.put((byte) 4);     // Protocol Version: 4
        buffer.putInt(9999);      // Your unique App ID
        buffer.putChar('\0');     // Empty Password (null terminator)

        byte[] data = buffer.array();
        DatagramPacket packet = new DatagramPacket(data, buffer.position(), address, PORT);
        socket.send(packet);
    }

    // Call this from your main UDP listener thread when ANY packet arrives
    public void setConnected() {
        this.isConnected.set(true);
    }
}
