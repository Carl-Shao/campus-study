package cn.campus.user.bo;

public record CreditPolicy(int credit, boolean blocked) {
    public CreditPolicy recordNoShow() {
        // TODO(练习): 区分首次和连续违约。
        int next = Math.max(0, credit - 10);
        return new CreditPolicy(next, blocked || next < 60);
    }
}
