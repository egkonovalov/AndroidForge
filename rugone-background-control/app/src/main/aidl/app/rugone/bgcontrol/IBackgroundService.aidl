package app.rugone.bgcontrol;
interface IBackgroundService {
    void destroy() = 16777114;
    String execute(String command);
}
