package dccc.edu.javafxdemo;

enum FlightType { ARRIVAL, DEPARTURE }

public class Flight {
    String flightNumber;
    FlightType type;
    int minuteInQueue;
    int minuteOutQueue;

    public Flight(String flightNumber, FlightType type, int minuteInQueue) {
        this.flightNumber = flightNumber;
        this.type = type;
        this.minuteInQueue = minuteInQueue;
    }

    public String toString() {
        return flightNumber;
    }

    public void setMinuteOutQueue(int minute) {
        this.minuteOutQueue = minute;
    }

    public void setMinuteInQueue(int minute) {
        this.minuteOutQueue = minute;
    }

    public int timeInQueue() {
        return minuteOutQueue - minuteInQueue;
    }
}