package app.alice.architecture.fixture.email.plan;

record PlanReminder(String userId, String user_email) {

    void sendTo(String email) {
    }
}
