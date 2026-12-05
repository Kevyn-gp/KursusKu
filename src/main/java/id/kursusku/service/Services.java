package id.kursusku.service;

import id.kursusku.dao.BillDao;
import id.kursusku.dao.CourseDao;
import id.kursusku.dao.EnrollmentDao;
import id.kursusku.dao.ExpenseDao;
import id.kursusku.dao.GradeDao;
import id.kursusku.dao.MeetingDao;
import id.kursusku.dao.RoomDao;
import id.kursusku.dao.ScheduleDao;
import id.kursusku.dao.StudentDao;
import id.kursusku.dao.TeacherDao;
import id.kursusku.dao.UserDao;
import id.kursusku.util.Database;

/** Seluruh service aplikasi, dirakit dari satu koneksi database. */
public record Services(AuthService auth, StudentService students, TeacherService teachers, RoomService rooms,
                       CourseService courses, EnrollmentService enrollments, ScheduleService schedules,
                       MeetingService meetings, GradeService grades, BillService bills, ExpenseService expenses,
                       OverviewService overview) {

    public static Services create(Database database) {
        StudentDao studentDao = new StudentDao(database);
        TeacherDao teacherDao = new TeacherDao(database);
        EnrollmentDao enrollmentDao = new EnrollmentDao(database);
        ScheduleDao scheduleDao = new ScheduleDao(database);
        StudentService students = new StudentService(studentDao);
        MeetingService meetings = new MeetingService(new MeetingDao(database), scheduleDao, teacherDao);
        BillService bills = new BillService(new BillDao(database));
        ExpenseService expenses = new ExpenseService(new ExpenseDao(database));
        return new Services(
                new AuthService(new UserDao(database)),
                students,
                new TeacherService(teacherDao),
                new RoomService(new RoomDao(database)),
                new CourseService(new CourseDao(database)),
                new EnrollmentService(enrollmentDao, studentDao),
                new ScheduleService(scheduleDao, teacherDao),
                meetings,
                new GradeService(new GradeDao(database), enrollmentDao),
                bills,
                expenses,
                new OverviewService(students, meetings, bills, expenses));
    }
}
