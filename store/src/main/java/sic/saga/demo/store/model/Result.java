package sic.saga.demo.store.model;


public class Result {
    private String status;
    private String datetime;

    public String getStatus() {
        return status;
    }

    @Override
    public String toString() {
        return "Result{" +
                "status='" + status + '\'' +
                ", datetime='" + datetime + '\'' +
                '}';
    }

    public Result(String status, String datetime) {
        this.status = status;
        this.datetime = datetime;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDatetime() {
        return datetime;
    }

    public void setDatetime(String datetime) {
        this.datetime = datetime;
    }
}

