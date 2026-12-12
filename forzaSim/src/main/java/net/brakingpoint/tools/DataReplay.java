package net.brakingpoint.tools;

import java.net.*;
import java.nio.file.*;

public class DataReplay {
    public static void main(String[] args) throws Exception {
        // The port your audioRaceCoach is listening on
        int port = 5003;
        InetAddress address = InetAddress.getByName("localhost");
        DatagramSocket socket = new DatagramSocket();

        // Path to your captured data
        byte[] allData = Files.readAllBytes(Paths.get("fm8.dat"));
        
        // Forza packets are typically 311 or 324 bytes
        int packetSize = 331; 
        int totalPackets = allData.length / packetSize;

        System.out.println("Starting replay of " + totalPackets + " packets to port " + port);

        for (int i = 0; i < totalPackets; i++) {
            byte[] packet = new byte[packetSize];
            System.arraycopy(allData, i * packetSize, packet, 0, packetSize);

            DatagramPacket datagram = new DatagramPacket(packet, packetSize, address, port);
            socket.send(datagram);

            // Sleep to mimic 60fps (16ms) or 120fps (8ms)
            // If you don't sleep, the coach will process a whole race in 1 second!
            Thread.sleep(16); 

            if (i % 500 == 0) System.out.println("Replayed " + i + " packets...");
        }

        socket.close();
        System.out.println("Replay complete.");
    }
}
