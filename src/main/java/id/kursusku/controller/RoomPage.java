package id.kursusku.controller;

import id.kursusku.model.Room;
import id.kursusku.service.RoomService;
import javafx.scene.control.TextField;

import java.util.List;

public class RoomPage extends CrudPage<Room> {

    private final RoomService service;
    private TextField name;

    public RoomPage(RoomService service) {
        this.service = service;
    }

    @Override protected String title() { return "Ruang"; }
    @Override protected String subtitle() { return "Ruang belajar yang bisa dipakai jadwal"; }
    @Override protected String entityName() { return "ruang"; }

    @Override
    protected void buildColumns() {
        column("Nama ruang", 300, Room::name);
    }

    @Override
    protected void buildForm() {
        name = field("Nama ruang", textField("Contoh: Ruang A"));
    }

    @Override
    protected List<Room> fetch() throws Exception {
        return service.findAll();
    }

    @Override
    protected void fill(Room r) {
        name.setText(r == null ? "" : r.name());
    }

    @Override
    protected Action prepareSave(Room current) {
        Room input = new Room(current == null ? null : current.id(), name.getText());
        return () -> service.save(input);
    }

    @Override
    protected Action prepareDelete(Room r) {
        return () -> service.delete(r.id());
    }

    @Override
    protected String describe(Room r) {
        return r.name();
    }
}
