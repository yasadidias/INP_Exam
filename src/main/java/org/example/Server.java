import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Server {
    private static final int PORT = 6000;

    public static final String ITEM_NAME = "Vintage Watch";
    public static final double STARTING_PRICE = 100.0;

    private static double highestBid = STARTING_PRICE;
    private static String highestBidder = "None";
    private static boolean isAuctionActive = true;

    private static final List<ClientHandler> clients = Collections.synchronizedList(new ArrayList<>());

    public static void main(String[] args) {
        System.out.println("[SERVER STARTED] Listening on port " + PORT);
        System.out.println("Item: " + ITEM_NAME + " | Starting Price: $" + STARTING_PRICE);

        Thread commandThread = new Thread(() -> {
            try (BufferedReader consoleReader = new BufferedReader(new InputStreamReader(System.in))) {
                String command;
                while (isAuctionActive && (command = consoleReader.readLine()) != null) {
                    if (command.trim().equalsIgnoreCase("END")) {
                        endAuction();
                        break;
                    }
                }
            } catch (IOException e) {
                System.out.println("[ERROR] Console reader error: " + e.getMessage());
            }
        });
        commandThread.setDaemon(true);
        commandThread.start();

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (isAuctionActive) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    if (!isAuctionActive) {
                        clientSocket.close();
                        break;
                    }
                    ClientHandler handler = new ClientHandler(clientSocket);
                    clients.add(handler);
                    new Thread(handler).start();
                } catch (IOException e) {
                    if (!isAuctionActive) break;
                    System.out.println("[ERROR] Connection acceptance error: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.out.println("[ERROR] Server exception: " + e.getMessage());
        }
    }

    public static synchronized boolean handleBid(double amount, String bidder, ClientHandler sender) {
        if (!isAuctionActive) {
            sender.sendMessage("REJECTED:Auction has already ended.");
            return false;
        }
        if (amount > highestBid) {
            highestBid = amount;
            highestBidder = bidder;
            System.out.println("[VALID BID] " + bidder + " bid $" + amount);
            broadcast("UPDATE:" + highestBid + ":" + highestBidder);
            return true;
        } else {
            System.out.println("[INVALID BID] " + bidder + " attempted bid of $" + amount + " (Current high: $" + highestBid + ")");
            sender.sendMessage("REJECTED:Your bid must be higher than the current highest bid ($" + highestBid + ").");
            return false;

        }
    }

    public static synchronized void removeClient(ClientHandler handler) {
        clients.remove(handler);

    }

    private static synchronized void endAuction() {
        if (!isAuctionActive) return;
        isAuctionActive = false;
        System.out.println("